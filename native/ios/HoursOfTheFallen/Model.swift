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
    var rank: String?; var tier: Int?; var lore: String?; var hours: String?; var d: String?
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
    var phase: String; var result: String?; var turn: Int; var hour: Int; var swaps: Int; var sealReady: Bool
    var me: Side; var op: Side
}
struct LogLine: Decodable, Hashable { var s: Int?; var title: String; var txt: String; var hp: [Int]? }
struct RevealResult: Decodable { var plays: [[Card]]; var log: [LogLine]; var turnPlayed: Int; var view: GameView }
struct Catalog: Decodable { var lang: String; var title: String; var diff: [String]; var diffNote: [String] }

/// One demon laid in a slot, with the ability picked for it.
struct SlotPlan: Identifiable { var card: Card; var ab = 0; var tgt = 0; var seal = false; var id: Int { card.uid } }

enum Screen { case loading(String), title, table, reveal(RevealResult) }

/// The whole app's state. The rules live in GameCore; this holds the player's choices and the last answers.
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
    private var core: GameCore?

    init() {
        let saved = UserDefaults.standard.string(forKey: "hotf.lang")
        Lang.current = saved ?? (Locale.preferredLanguages.first?.hasPrefix("vi") == true ? "vi" : "en")
        startCore()
    }

    func startCore() {
        core = GameCore(lang: Lang.current)
        screen = .loading(tr("Đang mở sách phép…", "Opening the grimoire…"))
        core?.call("catalog", as: Catalog.self) { [weak self] r in
            switch r { case .success(let c): self?.catalog = c; self?.screen = .title
                       case .failure(let e): self?.error = e.error }
        }
    }

    func switchLanguage() {
        Lang.current = Lang.current == "vi" ? "en" : "vi"
        UserDefaults.standard.set(Lang.current, forKey: "hotf.lang")
        startCore()
    }

    func newMatch(diff: Int) {
        screen = .loading(tr("Xáo bài…", "Shuffling…"))
        let seed = Int.random(in: 1..<Int(Int32.max))
        core?.call("newMatch", ["diff": diff, "seed": seed], as: GameView.self) { [weak self] r in
            guard let self else { return }
            switch r { case .success(let v): self.view = v; self.lastDiff = diff; self.clearPlan(); self.screen = .table
                       case .failure(let e): self.error = e.error; self.screen = .title }
        }
    }
    var lastDiff = 1

    func clearPlan() { slots = []; item = nil; spirit = nil; swapMode = false; checks = [:]; sealable = []; spAb = view?.me.spirit?.ab ?? 0 }

    var placed: Set<Int> { Set(slots.map { $0.card.uid } + [item?.uid, spirit?.uid].compactMap { $0 }) }
    var handLeft: [Card] { (view?.me.hand ?? []).filter { !placed.contains($0.uid) } }

    func tapHand(_ c: Card) {
        guard let v = view else { return }
        if swapMode {
            core?.call("swap", ["uid": c.uid], as: GameView.self) { [weak self] r in
                guard let self else { return }
                if case .success(let nv) = r { self.view = nv; if nv.swaps <= 0 { self.swapMode = false } }
            }
            return
        }
        switch c.kind {
        case "item": item = c
        case "spirit": spirit = c; spAb = 0
        default:
            guard slots.count < v.me.slots else { error = tr("Hết ô quỷ. Bấm giữ một lá trên bàn để rút về.", "No free demon slot. Press and hold a card on the table to take it back."); return }
            slots.append(SlotPlan(card: c)); refreshCheck()
        }
    }

    func cycleAbility(_ k: Int) {
        guard k < slots.count, let abil = slots[k].card.abil, let v = view else { return }
        var s = slots[k]
        if abil[s.ab].targeted == true && s.tgt + 1 < v.op.slots { s.tgt += 1 } else { s.ab = (s.ab + 1) % abil.count; s.tgt = 0 }
        slots[k] = s; refreshCheck()
    }

    func takeBack(_ k: Int) { guard k < slots.count else { return }; slots.remove(at: k); refreshCheck() }

    func toggleSeal(_ k: Int) {
        let on = !slots[k].seal
        for i in slots.indices { slots[i].seal = false }
        slots[k].seal = on; refreshCheck()
    }

    func cycleSpiritAbility() {
        let n = spirit?.abil?.count ?? view?.me.spirit?.abil.count ?? 1
        spAb = (spAb + 1) % max(1, n)
    }

    private var plan: [String: Any] {
        var a: [String: Any] = ["slots": slots.map { ["uid": $0.card.uid, "ab": $0.ab, "tgt": $0.tgt, "seal": $0.seal] }, "spAb": spAb]
        if let item { a["item"] = item.uid }
        if let spirit { a["spirit"] = spirit.uid }
        return a
    }

    private struct CheckAnswer: Decodable { struct S: Decodable { var uid: Int; var cond: [Cond]; var sealable: Bool? }; var slots: [S] }
    func refreshCheck() {
        if slots.isEmpty { checks = [:]; sealable = []; return }
        core?.call("check", plan, as: CheckAnswer.self) { [weak self] r in
            if case .success(let a) = r {
                self?.checks = Dictionary(a.slots.map { ($0.uid, $0.cond) }, uniquingKeysWith: { x, _ in x })
                self?.sealable = Set(a.slots.filter { $0.sealable == true }.map { $0.uid })
            }
        }
    }

    func reveal() {
        screen = .loading(tr("Lật bài…", "Revealing…"))
        core?.call("reveal", plan, as: RevealResult.self) { [weak self] r in
            guard let self else { return }
            switch r { case .success(let res): self.view = res.view; self.screen = .reveal(res)
                       case .failure(let e): self.error = e.error; self.screen = .table }
        }
    }

    func nextTurn() { clearPlan(); screen = .table }
    func leave() { view = nil; screen = .title }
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
