import Foundation
import SwiftUI

/// The app's own words, in Vietnamese and English, like tr() in the web game. Vietnamese comes first.
func tr(_ vi: String, _ en: String) -> String { Lang.current == "en" ? en : vi }
enum Lang { static var current = "vi" }

// What native/core/api.js answers, as Swift values.
struct Abil: Decodable, Hashable { var n: String; var d: String; var fx: String?; var ph: String?; var targeted: Bool? }
struct Cond: Decodable, Hashable { var t: String; var ok: Bool; var time: Bool? }
struct Card: Decodable, Hashable, Identifiable {
    var uid: Int; var id: String; var kind: String; var name: String
    var rank: String?; var tier: Int?; var lore: String?; var tale: String?; var hours: String?; var d: String?
    var abil: [Abil]?; var timed: Bool?; var cond: [Cond]?
    // only on revealed plays
    var ab: Int?; var failed: Bool?
    var identity: String { "\(uid)-\(id)" }
    var canCall: Bool { (cond ?? []).allSatisfy { $0.ok } }
}
struct Spirit: Decodable, Hashable { var id: String; var name: String; var left: Int; var ab: Int; var abil: [Abil] }
struct TableItem: Decodable, Hashable { var id: String?; var name: String?; var active: Bool; var hidden: Bool? }
struct Status: Decodable, Hashable { var left: Int?; var wait: Int?; var lv: Int? }
struct Side: Decodable {
    var hp: Int; var maxHp: Int; var st: [String: Status]?; var spirit: Spirit?; var slots: Int; var handCount: Int
    var hand: [Card]?; var items: [TableItem]?; var shown: [Card]?; var sealCd: Int?
}
struct GameView: Decodable {
    var phase: String; var result: String?; var turn: Int; var hour: Int; var nextHour: Int?; var swaps: Int; var sealReady: Bool
    var ranksNow: [String]?; var music: String?
    var me: Side; var op: Side
}
struct LogLine: Decodable, Hashable { var s: Int?; var title: String; var txt: String; var hp: [Int]?; var sfx: String? }
struct RevealResult: Decodable { var plays: [[Card]]; var log: [LogLine]; var turnPlayed: Int; var view: GameView }
struct RulePage: Decodable, Hashable { var title: String; var lines: [String]?; var table: [[String]]?; var steps: [String]?; var list: [[String]]? }
struct Catalog: Decodable { var lang: String; var title: String; var diff: [String]; var diffNote: [String]; var rules: [RulePage]?; var demons: [Card]? }

/// One demon laid in a slot, with the ability picked for it.
struct SlotPlan: Identifiable { var card: Card; var ab = 0; var tgt = 0; var seal = false; var id: Int { card.uid } }

enum Screen { case loading(String), title, lobby, rules, grimoire, table, reveal(RevealResult), end(String?) }

/// The whole app's state. The rules live in GameCore; online, the server decides and GameCore turns its
/// messages into the same views. This holds the player's choices and the last answers.
final class Game: ObservableObject {
    @Published var screen: Screen = .loading("")
    @Published var catalog: Catalog?
    @Published var view: GameView?
    @Published var slots: [SlotPlan] = []
    // laying or taking back an item or a familiar can change what the demons' conditions say
    @Published var item: Card? { didSet { if item?.uid != oldValue?.uid { refreshCheck() } } }
    @Published var spirit: Card? { didSet { if spirit?.uid != oldValue?.uid { refreshCheck() } } }
    @Published var spAb = 0
    @Published var swapMode = false
    @Published var checks: [Int: [Cond]] = [:]
    @Published var sealable: Set<Int> = []  // slots whose demon is out of its hour: the Seal may bind them
    @Published var error: String?
    @Published var guide: Guide?
    @Published var musicOn: Bool
    @Published var sfxOn: Bool

    // online: what the server last said
    @Published var online = false
    @Published var waiting = false
    @Published var opReady = false
    @Published var opName = ""
    @Published var lobbyStatus = ""
    @Published var roomCode = ""
    @Published var rematch = ""
    @Published var opAway = ""
    @Published var deadline = Date()
    @Published var playerName: String { didSet { UserDefaults.standard.set(playerName, forKey: "hotf.name") } }
    private var pendingAction: String?, pendingCode: String?
    private var lobbyAction: String?  // what the lobby is waiting on (quick, create, join), sent again after a dropped line

    let sound = Sound()
    private let net = Net()
    private var core: GameCore?

    init() {
        let saved = UserDefaults.standard.string(forKey: "hotf.lang")
        Lang.current = saved ?? (Locale.preferredLanguages.first?.hasPrefix("vi") == true ? "vi" : "en")
        playerName = UserDefaults.standard.string(forKey: "hotf.name") ?? ""
        musicOn = UserDefaults.standard.object(forKey: "hotf.music") as? Bool ?? true
        sfxOn = UserDefaults.standard.object(forKey: "hotf.sfx") as? Bool ?? true
        net.onMessage = { [weak self] m in self?.netMessage(m) }
        net.onStatus = { [weak self] s in self?.netStatus(s) }
        startCore()
    }

    func startCore() {
        core = GameCore(lang: Lang.current)
        screen = .loading(tr("Đang mở sách phép…", "Opening the grimoire…"))
        core?.call("catalog", as: Catalog.self) { [weak self] r in
            switch r { case .success(let c): self?.catalog = c; self?.showTitle()
                       case .failure(let e): self?.error = e.error }
        }
    }

    func showTitle() {
        if online { net.close(); online = false }
        view = nil; guide = nil; waiting = false; lobbyAction = nil
        sound.play(music: "title")
        screen = .title
    }

    func switchLanguage() {
        Lang.current = Lang.current == "vi" ? "en" : "vi"
        UserDefaults.standard.set(Lang.current, forKey: "hotf.lang")
        startCore()
    }

    func toggleMusic() { sound.musicOn.toggle(); musicOn = sound.musicOn }
    func toggleSfx() { sound.sfxOn.toggle(); sfxOn = sound.sfxOn }

    func newMatch(diff: Int, tutorial: Bool = false) {
        online = false; waiting = false
        screen = .loading(tr("Xáo bài…", "Shuffling…"))
        sound.play("shuffle")
        let seed = Int.random(in: 1..<Int(Int32.max))
        core?.call("newMatch", ["diff": diff, "seed": seed, "tutorial": tutorial], as: GameView.self) { [weak self] r in
            guard let self else { return }
            switch r { case .success(let v): self.view = v; self.lastDiff = diff; self.guide = tutorial ? Guide() : nil; self.clearPlan(); self.showTable()
                       case .failure(let e): self.error = e.error; self.screen = .title }
        }
    }
    var lastDiff = 1

    func showTable() { sound.play(music: view?.music ?? "day"); screen = .table }

    func clearPlan() { slots = []; item = nil; spirit = nil; swapMode = false; checks = [:]; sealable = []; spAb = view?.me.spirit?.ab ?? 0 }

    var placed: Set<Int> { Set(slots.map { $0.card.uid } + [item?.uid, spirit?.uid].compactMap { $0 }) }
    var handLeft: [Card] { (view?.me.hand ?? []).filter { !placed.contains($0.uid) } }

    // ---------------------------------------------------------------- the lesson

    func guideNext() {
        guard var g = guide else { return }
        sound.play("page", volume: 0.6)
        if !g.next() { guide = nil; return }
        guide = g
        if let give = g.step.give, !online {
            core?.call("tutorialGive", ["kind": give], as: GameView.self) { [weak self] r in
                if case .success(let v) = r { self?.view = v; self?.refreshCheck() }
            }
        }
    }
    func guideCheck(_ happened: Guide.Wait) { if let g = guide, g.step.wait == happened { guideNext() } }
    func skipGuide() { guide = nil }

    // ---------------------------------------------------------------- laying cards

    func tapHand(_ c: Card) {
        guard let v = view, !waiting else { return }
        if swapMode {
            sound.play("shuffle", volume: 0.6)
            if online { net.send(["t": "swap", "uid": c.uid]); return }  // the server swaps it and sends the new hand
            core?.call("swap", ["uid": c.uid], as: GameView.self) { [weak self] r in
                guard let self else { return }
                if case .success(let nv) = r { self.view = nv; if nv.swaps <= 0 { self.swapMode = false } }
            }
            return
        }
        sound.play("place", volume: 0.7)
        switch c.kind {
        case "item": item = c
        case "spirit": spAb = 0; spirit = c  // the ability first: setting the familiar sends the draft
        default:
            guard slots.count < v.me.slots else { error = tr("Hết ô quỷ. Bấm giữ một lá trên bàn để rút về.", "No free demon slot. Press and hold a card on the table to take it back."); return }
            slots.append(SlotPlan(card: c)); refreshCheck()
            guideCheck(.placed)
        }
    }

    func cycleAbility(_ k: Int) {
        guard !waiting, k < slots.count, let abil = slots[k].card.abil, let v = view else { return }
        var s = slots[k]
        if abil[s.ab].targeted == true && s.tgt + 1 < v.op.slots { s.tgt += 1 } else { s.ab = (s.ab + 1) % abil.count; s.tgt = 0 }
        slots[k] = s; refreshCheck()
    }

    func takeBack(_ k: Int) { guard !waiting, k < slots.count else { return }; slots.remove(at: k); refreshCheck() }

    func toggleSeal(_ k: Int) {
        guard !waiting, k < slots.count else { return }
        let on = !slots[k].seal
        for i in slots.indices { slots[i].seal = false }
        slots[k].seal = on
        if on { sound.play("bell", volume: 0.5) }
        refreshCheck()
    }

    func cycleSpiritAbility() {
        guard !waiting else { return }
        let n = spirit?.abil?.count ?? view?.me.spirit?.abil.count ?? 1
        spAb = (spAb + 1) % max(1, n)
        syncDraft()
    }

    private var plan: [String: Any] {
        var a: [String: Any] = ["slots": slots.map { ["uid": $0.card.uid, "ab": $0.ab, "tgt": $0.tgt, "seal": $0.seal] }, "spAb": spAb]
        if let item { a["item"] = item.uid }
        if let spirit { a["spirit"] = spirit.uid }
        return a
    }

    private struct CheckAnswer: Decodable { struct S: Decodable { var uid: Int; var cond: [Cond]; var sealable: Bool? }; var slots: [S] }
    /// Online: tell the server what lies on the table now, so a turn that runs out of time is revealed as laid.
    private func syncDraft() {
        guard online, !waiting, view?.phase == "plan" else { return }
        core?.call("netDraft", plan) { [weak self] data in
            guard let self, !self.waiting, let d = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any], d["error"] == nil else { return }
            self.net.send(["t": "draft", "d": d])
        }
    }

    func refreshCheck() {
        syncDraft()
        if slots.isEmpty { checks = [:]; sealable = []; return }
        core?.call("check", plan, as: CheckAnswer.self) { [weak self] r in
            if case .success(let a) = r {
                self?.checks = Dictionary(a.slots.map { ($0.uid, $0.cond) }, uniquingKeysWith: { x, _ in x })
                self?.sealable = Set(a.slots.filter { $0.sealable == true }.map { $0.uid })
            }
        }
    }

    func reveal() {
        if online {
            core?.call("netDraft", plan) { [weak self] data in
                guard let self else { return }
                guard let d = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any], d["error"] == nil else {
                    self.error = String(data: data, encoding: .utf8); return
                }
                self.net.send(["t": "ready", "d": d])
                self.waiting = true; self.swapMode = false
                self.sound.play("reveal", volume: 0.6)
            }
            return
        }
        screen = .loading(tr("Lật bài…", "Revealing…"))
        core?.call("reveal", plan, as: RevealResult.self) { [weak self] r in
            guard let self else { return }
            switch r { case .success(let res): self.view = res.view; self.sound.play("reveal"); self.screen = .reveal(res)
                       case .failure(let e): self.error = e.error; self.screen = .table }
        }
    }

    func nextTurn() {
        clearPlan(); showTable()
        sound.play("bell", volume: 0.5)
        if online { net.send("atplan") }
        guideCheck(.revealed)
    }

    func leave() {
        if online { net.send("surrender") }
        showTitle()
    }

    // ---------------------------------------------------------------- online

    func showLobby() {
        online = true; view = nil
        sound.play(music: "title")
        screen = .lobby
    }

    func go(_ action: String, code: String? = nil) {
        pendingAction = action; pendingCode = code
        if net.isOpen { afterWelcome() } else { net.connect(name: playerName.trimmingCharacters(in: .whitespaces), lang: Lang.current) }
    }

    /// Back after a dropped line: lay the cards again the way the server still has them (restoreDraft() on the web).
    private func restoreDraft(_ d: [String: Any]?) {
        guard let d, let me = view?.me else { return }
        var byUid = Dictionary((me.hand ?? []).map { ($0.uid, $0) }, uniquingKeysWith: { a, _ in a })
        func num(_ v: Any?) -> Int? { (v as? NSNumber)?.intValue }
        var laid: [SlotPlan] = []
        for x in (d["slots"] as? [Any]) ?? [] {
            guard laid.count < me.slots, let x = x as? [String: Any], let uid = num(x["uid"]), let c = byUid.removeValue(forKey: uid) else { continue }
            laid.append(SlotPlan(card: c, ab: num(x["ab"]) ?? 0, tgt: num(x["tgt"]) ?? 0, seal: x["seal"] as? Bool ?? false))
        }
        slots = laid
        if let u = num(d["item"]) { item = byUid.removeValue(forKey: u) }
        if let u = num(d["spirit"]) { spirit = byUid.removeValue(forKey: u) }
        if let a = num(d["spAb"]) { spAb = a }
        refreshCheck()
    }

    func cancelLobby() { net.send("cancel"); lobbyStatus = ""; roomCode = ""; lobbyAction = nil; showTitle() }

    private func afterWelcome() {
        guard let a = pendingAction else { return }
        pendingAction = nil
        lobbyAction = a
        var m: [String: Any] = ["t": a]
        if a == "join" { m["code"] = pendingCode ?? "" }
        net.send(m)
        lobbyStatus = a == "quick" ? tr("Đang chờ người chơi khác…", "Waiting for another player…")
            : a == "create" ? tr("Đang tạo phòng…", "Making the room…") : tr("Đang vào phòng…", "Joining the room…")
        roomCode = ""
    }

    private func netStatus(_ s: String) {
        guard online else { return }
        switch s {
        case "waking": lobbyStatus = tr("Đang đánh thức máy chủ, có khi mất một phút…", "Waking the server; this can take a minute…")
        case "error": lobbyStatus = tr("Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.", "Couldn't reach the server. Check your connection and try again.")
        case "lost": if view != nil { opAway = tr("Mất kết nối, đang nối lại…", "Connection lost, reconnecting…") }
        case "open": if opAway == tr("Mất kết nối, đang nối lại…", "Connection lost, reconnecting…") { opAway = "" }
        default: break
        }
    }

    private func netMessage(_ m: [String: Any]) {
        guard online else { return }
        let t = m["t"] as? String ?? ""
        func ms(_ k: String) -> Double { (m[k] as? NSNumber)?.doubleValue ?? 0 }
        switch t {
        case "welcome":
            if (m["inMatch"] as? Bool) == true { break } // the server sends "resume" next
            if let v = view, v.phase != "end" {
                // the line came back but the match is gone (the server restarted, or the match ended meanwhile)
                view = nil; waiting = false; opAway = ""
                lobbyStatus = tr("Trận vừa rồi không còn trên máy chủ. Bạn có thể ghép trận mới.", "That match is no longer on the server. You can start a new one.")
                screen = .lobby
            } else {
                // a dropped line takes us out of the queue and closes our room on the server: ask again
                if pendingAction == nil, view == nil, let a = lobbyAction { pendingAction = a }
                afterWelcome()
            }
        case "queued": lobbyStatus = tr("Đang chờ người chơi khác…", "Waiting for another player…")
        case "room":
            roomCode = m["code"] as? String ?? ""
            lobbyStatus = tr("Gửi mã này cho bạn bè và chờ họ vào.", "Send this code to a friend and wait for them to join.")
        case "error": lobbyStatus = m["msg"] as? String ?? ""; if view != nil { error = lobbyStatus } else { lobbyAction = nil }
        case "start", "resume":
            opName = m["opName"] as? String ?? ""
            waiting = m["ready"] as? Bool ?? false; opReady = m["opReady"] as? Bool ?? false; rematch = ""; opAway = ""
            deadline = Date().addingTimeInterval(m["deadlineMs"] != nil ? ms("deadlineMs") / 1000 : (m["turnSecs"] != nil ? ms("turnSecs") : 90))
            lobbyStatus = ""; roomCode = ""; lobbyAction = nil
            core?.call("netStart", m, as: GameView.self) { [weak self] r in
                guard let self else { return }
                switch r {
                case .success(let v):
                    self.view = v; self.clearPlan(); self.restoreDraft(m["draft"] as? [String: Any]); self.syncDraft(); self.showTable()
                    if !self.waiting { self.net.send("atplan") }
                    self.sound.play("shuffle")
                case .failure(let e): self.error = e.error
                }
            }
        case "hand":
            core?.call("netHand", m, as: GameView.self) { [weak self] r in
                if case .success(let v) = r { self?.view = v; if v.swaps <= 0 { self?.swapMode = false } }
            }
        case "deadline": deadline = Date().addingTimeInterval(ms("ms") / 1000)
        case "opready": opReady = true
        case "timeup": waiting = true; error = tr("Hết giờ: bài trên bàn được lật như đang để.", "Time's up: your cards are revealed as they lie.")
        case "opaway": opAway = tr("Đối thủ mất kết nối, đang chờ họ quay lại…", "Your opponent dropped out; waiting for them to come back…")
        case "opback": opAway = ""
        case "result":
            let secs = m["turnSecs"] != nil ? ms("turnSecs") : 90
            core?.call("netResult", m, as: RevealResult.self) { [weak self] r in
                guard let self else { return }
                switch r {
                case .success(let res):
                    self.waiting = false; self.opReady = false
                    self.deadline = Date().addingTimeInterval(secs)
                    self.view = res.view
                    // the server's next turn starts now with no draft: send the plan as it will show (the familiar's ability)
                    if res.view.phase == "plan" { self.clearPlan(); self.syncDraft() }
                    self.sound.play("reveal"); self.screen = .reveal(res)
                case .failure(let e): self.error = e.error
                }
            }
        case "end":
            let why = m["reason"] as? String == "surrender" ? tr("Một bên đã bỏ cuộc.", "One side gave up.") : tr("Một bên đã rời trận quá lâu.", "One side was gone too long.")
            core?.call("netEnd", m, as: GameView.self) { [weak self] r in
                guard let self else { return }
                if case .success(let v) = r { self.view = v; self.showEnd(why) }
            }
        case "rematch":
            let st = m["state"] as? String
            rematch = st == "waiting" ? tr("Đang chờ đối thủ đồng ý đấu lại…", "Waiting for your opponent to agree…")
                : st == "opwants" ? tr("Đối thủ muốn đấu lại.", "Your opponent wants a rematch.") : tr("Đối thủ đã rời đi.", "Your opponent has left.")
        default: break
        }
    }

    func askRematch() { net.send("rematch") }

    func showEnd(_ why: String?) {
        let r = view?.result
        sound.play(r == "win" ? "win" : "lose")
        screen = .end(why)
    }
}

enum Ink {
    static let bg = Color(red: 13 / 255, green: 8 / 255, blue: 6 / 255)
    static let text = Color(red: 232 / 255, green: 217 / 255, blue: 181 / 255)
    static let gold = Color(red: 226 / 255, green: 177 / 255, blue: 60 / 255)
    static let dim = Color(red: 150 / 255, green: 132 / 255, blue: 100 / 255)
    static let red = Color(red: 1, green: 140 / 255, blue: 110 / 255)
    static let green = Color(red: 159 / 255, green: 224 / 255, blue: 138 / 255)
    static let panel = Color(red: 36 / 255, green: 24 / 255, blue: 16 / 255)
}
