import SwiftUI
import UIKit

@main
struct HoursOfTheFallenApp: App {
    @StateObject private var game = Game()
    var body: some Scene {
        WindowGroup {
            RootView().environmentObject(game).preferredColorScheme(.dark)
        }
    }
}

struct RootView: View {
    @EnvironmentObject var game: Game
    var body: some View {
        ZStack {
            Ink.bg.ignoresSafeArea()
            switch game.screen {
            case .loading(let s): Text(s).font(.system(.title3, design: .serif)).foregroundColor(Ink.dim)
            case .title: TitleView()
            case .table: TableView()
            case .reveal(let r): RevealView(result: r)
            }
        }
        .alert(tr("Thông báo", "Notice"), isPresented: Binding(get: { game.error != nil }, set: { if !$0 { game.error = nil } })) {
            Button(tr("Đóng", "Close"), role: .cancel) { game.error = nil }
        } message: { Text(game.error ?? "") }
    }
}

// ---------------------------------------------------------------- shared pieces

struct Panel<Content: View>: View {
    let content: Content
    init(@ViewBuilder _ c: () -> Content) { content = c() }
    var body: some View {
        VStack(alignment: .leading, spacing: 4) { content }
            .padding(10).frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 6).fill(Ink.panel))
            .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(red: 90 / 255, green: 66 / 255, blue: 40 / 255)))
    }
}

struct Pill: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(.body, design: .serif)).foregroundColor(Ink.text)
            .padding(.vertical, 10).padding(.horizontal, 12).frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 6).fill(Color(red: 52 / 255, green: 34 / 255, blue: 20 / 255).opacity(configuration.isPressed ? 0.6 : 1)))
            .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(red: 140 / 255, green: 100 / 255, blue: 50 / 255)))
    }
}

func serif(_ s: String, _ size: CGFloat = 16, _ c: Color = Ink.text) -> some View {
    Text(s).font(.system(size: size, design: .serif)).foregroundColor(c).fixedSize(horizontal: false, vertical: true)
}

func artImage(_ id: String) -> UIImage? {
    guard let url = Bundle.main.url(forResource: id, withExtension: "jpg", subdirectory: "art") else { return nil }
    return UIImage(contentsOfFile: url.path)
}

func cardLine(_ c: Card) -> String {
    switch c.kind {
    case "demon":
        var s = "\(c.name) · \(c.rank ?? "") · \(c.hours ?? "")"
        if c.cond != nil { s += c.canCall ? tr("  ✓ gọi được", "  ✓ can be called") : tr("  ✗ chưa đủ điều kiện", "  ✗ conditions not met") }
        return s
    case "spirit": return c.name + tr(" · tinh linh", " · familiar")
    default: return c.name + tr(" · vật phẩm", " · item")
    }
}

struct CardDetail: View {
    let card: Card
    @Environment(\.dismiss) var dismiss
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 8) {
                    if let img = artImage(card.id) { Image(uiImage: img).resizable().scaledToFit().frame(maxHeight: 260).frame(maxWidth: .infinity) }
                    if let r = card.rank { serif("\(r) · \(card.hours ?? "")", 14, Ink.dim) }
                    if let l = card.lore { serif(l) }
                    if let d = card.d { serif(d) }
                    ForEach(card.abil ?? [], id: \.self) { a in serif("• \(a.n): \(a.d)") }
                    ForEach(card.cond ?? [], id: \.self) { c in serif((c.ok ? "✓ " : "✗ ") + c.t, 15, c.ok ? Ink.green : Ink.red) }
                }.padding()
            }
            .background(Ink.bg)
            .navigationTitle(card.name)
            .toolbar { Button(tr("Đóng", "Close")) { dismiss() } }
        }
    }
}

// ---------------------------------------------------------------- title

struct TitleView: View {
    @EnvironmentObject var game: Game
    var body: some View {
        ScrollView {
            VStack(spacing: 10) {
                serif(game.catalog?.title ?? "Hours of the Fallen", 32, Ink.gold)
                serif(tr("Giờ Của Kẻ Sa Ngã", "Hours of the Fallen"), 16, Ink.dim)
                Spacer().frame(height: 16)
                serif(tr("Chọn đối thủ", "Choose your opponent"), 18)
                ForEach(0..<4, id: \.self) { i in
                    Button { game.newMatch(diff: i) } label: {
                        VStack(alignment: .leading) {
                            Text(game.catalog?.diff[i] ?? "\(i + 1)")
                            Text(game.catalog?.diffNote[i] ?? "").font(.system(size: 13, design: .serif)).foregroundColor(Ink.dim)
                        }
                    }.buttonStyle(Pill())
                }
                Spacer().frame(height: 16)
                Button(Lang.current == "vi" ? "English" : "Tiếng Việt") { game.switchLanguage() }.buttonStyle(Pill())
            }.padding()
        }
    }
}

// ---------------------------------------------------------------- the table

struct TableView: View {
    @EnvironmentObject var game: Game
    @State private var detail: Card?
    @State private var askLeave = false

    var body: some View {
        if let v = game.view {
            ScrollView {
                VStack(alignment: .leading, spacing: 8) {
                    serif(tr("Lượt \(v.turn) · \(v.hour) giờ", "Turn \(v.turn) · \(v.hour):00"), 20, Ink.gold)
                    serif(tr("Bạn ", "You ") + "\(v.me.hp)/\(v.me.maxHp)\(statusLine(v.me))     " + tr("Địch ", "Foe ") + "\(v.op.hp)/\(v.op.maxHp)\(statusLine(v.op))")

                    Panel {
                        serif(tr("Phe địch", "The foe"), 15, Ink.gold)
                        serif(tr("Trên tay \(v.op.handCount) lá", "In hand: \(v.op.handCount) cards") + " · "
                              + tr("Ô vật phẩm: ", "Item slot: ") + ((v.op.items ?? []).isEmpty ? tr("trống", "empty") : tr("có một lá úp", "one card face down")), 14)
                        if let sp = v.op.spirit { serif(spiritLine(sp), 14) }
                        ForEach(v.op.shown ?? [], id: \.identity) { c in
                            Button(tr("Bạn thấy: ", "You see: ") + cardLine(c)) { detail = c }.buttonStyle(Pill())
                        }
                    }

                    Panel {
                        serif(tr("Bàn của bạn", "Your table"), 15, Ink.gold)
                        ForEach(v.me.items ?? [], id: \.self) { it in
                            serif((it.name ?? "") + (it.active ? "" : tr(" (có hiệu lực từ lượt sau)", " (works from next turn)")), 14)
                        }
                        if let sp = v.me.spirit { serif(spiritLine(sp), 14) }
                        ForEach(0..<v.me.slots, id: \.self) { k in slotRow(k, v) }
                        if let it = game.item {
                            Button(tr("Vật phẩm: ", "Item: ") + it.name + tr("  (bấm để rút về)", "  (tap to take back)")) { game.item = nil }.buttonStyle(Pill())
                        }
                        if let sp = game.spirit {
                            Button(tr("Tinh linh mới: ", "New familiar: ") + sp.name + " · " + (sp.abil?[safe: game.spAb]?.n ?? "") + tr("  (bấm đổi chiêu, giữ để rút về)", "  (tap to change, hold to take back)")) { game.cycleSpiritAbility() }
                                .buttonStyle(Pill())
                                .simultaneousGesture(LongPressGesture().onEnded { _ in game.spirit = nil })
                        } else if let sp = v.me.spirit {
                            Button(tr("Chiêu của tinh linh: ", "Familiar's ability: ") + (sp.abil[safe: game.spAb]?.n ?? "")) { game.cycleSpiritAbility() }.buttonStyle(Pill())
                        }
                        ForEach(game.slots) { s in
                            ForEach(game.checks[s.card.uid] ?? [], id: \.self) { c in
                                serif((c.ok ? "✓ " : "✗ ") + s.card.name + ": " + c.t, 13, c.ok ? Ink.green : Ink.red)
                            }
                        }
                    }

                    HStack {
                        Button(game.swapMode ? tr("Thôi đổi", "Stop swapping") : tr("Đổi lá (còn \(v.swaps))", "Swap (\(v.swaps) left)")) {
                            game.swapMode = !game.swapMode && v.swaps > 0
                        }.buttonStyle(Pill()).disabled(v.swaps <= 0 && !game.swapMode)
                        Button(tr("Lật bài", "Reveal")) { game.reveal() }.buttonStyle(Pill())
                    }

                    serif(game.swapMode ? tr("Bấm một lá để đổi nó lấy lá mới", "Tap a card to swap it for a new one")
                          : tr("Bấm lá để đặt ra bàn · giữ lâu để xem kỹ", "Tap a card to lay it · hold to read it"), 14, Ink.dim)
                    ForEach(game.handLeft, id: \.identity) { c in
                        Button { game.tapHand(c) } label: { Text(cardLine(c)).foregroundColor(c.tier == 3 ? Ink.gold : Ink.text) }
                            .buttonStyle(Pill())
                            .simultaneousGesture(LongPressGesture().onEnded { _ in detail = c })
                    }
                    Spacer().frame(height: 12)
                    Button(tr("Bỏ ván, về màn đầu", "Leave the match")) { askLeave = true }.buttonStyle(Pill())
                }.padding()
            }
            .sheet(item: $detail) { CardDetail(card: $0) }
            .confirmationDialog(tr("Bỏ ván này?", "Leave this match?"), isPresented: $askLeave, titleVisibility: .visible) {
                Button(tr("Bỏ ván", "Leave"), role: .destructive) { game.leave() }
                Button(tr("Ở lại", "Stay"), role: .cancel) {}
            }
        }
    }

    @ViewBuilder func slotRow(_ k: Int, _ v: GameView) -> some View {
        if k < game.slots.count {
            let s = game.slots[k]
            let a = s.card.abil?[safe: s.ab]
            let aim = a?.targeted == true ? tr(" → ô địch \(s.tgt + 1)", " → foe slot \(s.tgt + 1)") : ""
            Button {
                game.cycleAbility(k)
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    Text("\(k + 1). \(s.card.name) · \(a?.n ?? "")\(aim)")
                    Text(a?.d ?? "").font(.system(size: 13, design: .serif)).foregroundColor(Ink.dim)
                    Text(tr("bấm đổi chiêu, giữ để rút về", "tap to change ability, hold to take back")).font(.system(size: 11, design: .serif)).foregroundColor(Ink.dim)
                }
            }
            .buttonStyle(Pill())
            .simultaneousGesture(LongPressGesture().onEnded { _ in game.takeBack(k) })
            if v.sealReady && (game.sealable.contains(s.card.uid) || s.seal) {
                Button(s.seal ? tr("✦ Ấn Solomon đang giữ con này (bấm để bỏ)", "✦ Solomon's Seal binds this one (tap to let go)")
                       : tr("Dùng Ấn Solomon cho con này", "Use Solomon's Seal on this one")) { game.toggleSeal(k) }.buttonStyle(Pill())
            }
        } else {
            serif(tr("Ô quỷ \(k + 1): trống", "Demon slot \(k + 1): empty"), 14, Ink.dim)
        }
    }
}


func spiritLine(_ sp: Spirit) -> String { tr("Tinh linh \(sp.name), còn \(sp.left) lượt", "Familiar: \(sp.name), \(sp.left) turns left") }

func statusLine(_ s: Side) -> String {
    let names: [(String, String)] = [("wound", tr("Vết thương", "Wound")), ("sick", tr("Bệnh", "Sick")), ("courage", tr("Dũng khí", "Courage")), ("fear", tr("Sợ hãi", "Fear"))]
    let on = names.filter { s.st?[$0.0] != nil }.map { $0.1 }
    return on.isEmpty ? "" : " (" + on.joined(separator: ", ") + ")"
}

extension Array { subscript(safe i: Int) -> Element? { indices.contains(i) ? self[i] : nil } }

// ---------------------------------------------------------------- the reveal

struct RevealView: View {
    @EnvironmentObject var game: Game
    let result: RevealResult
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                serif(tr("Lượt \(result.turnPlayed): lật bài", "Turn \(result.turnPlayed): the reveal"), 20, Ink.gold)
                ForEach(0..<2, id: \.self) { s in serif(playsLine(s), 15) }
                ForEach(Array(result.log.enumerated()), id: \.offset) { _, e in
                    Panel {
                        serif((e.s == 0 ? tr("Bạn · ", "You · ") : tr("Địch · ", "Foe · ")) + e.title, 14, e.s == 0 ? Ink.gold : Ink.red)
                        serif(e.txt, 14)
                        if let hp = e.hp, hp.count == 2 { serif(tr("Máu: bạn \(hp[0]), địch \(hp[1])", "HP: you \(hp[0]), foe \(hp[1])"), 12, Ink.dim) }
                    }
                }
                if result.view.phase == "end" {
                    let r = result.view.result
                    serif(r == "win" ? tr("Bạn thắng.", "You win.") : r == "lose" ? tr("Bạn đã gục.", "You have fallen.") : tr("Cả hai cùng gục.", "Both of you fall."), 24, Ink.gold)
                    Button(tr("Đánh ván mới", "New match")) { game.newMatch(diff: game.lastDiff) }.buttonStyle(Pill())
                    Button(tr("Về màn đầu", "Back to the title")) { game.leave() }.buttonStyle(Pill())
                } else {
                    Button(tr("Sang lượt sau", "Next turn")) { game.nextTurn() }.buttonStyle(Pill())
                }
            }.padding()
        }
    }

    func playsLine(_ s: Int) -> String {
        let p = result.plays[safe: s] ?? []
        let who = s == 0 ? tr("Bạn gọi", "You call") : tr("Địch gọi", "The foe calls")
        if p.isEmpty { return who + ": " + tr("không ai", "no one") }
        return who + ": " + p.map { c in
            let a = c.abil?[safe: c.ab ?? 0]?.n ?? ""
            return "\(c.name) (\(a))" + (c.failed == true ? tr(" · phản chủ!", " · turns on its caller!") : "")
        }.joined(separator: ", ")
    }
}
