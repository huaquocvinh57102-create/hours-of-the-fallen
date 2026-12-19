import SwiftUI
import UIKit

@main
struct HoursOfTheFallenApp: App {
    @StateObject private var game = Game()
    @Environment(\.scenePhase) private var phase
    var body: some Scene {
        WindowGroup {
            RootView().environmentObject(game).preferredColorScheme(.dark)
        }
        .onChange(of: phase) { p in if p == .active { game.sound.resume() } else if p == .background { game.sound.pause() } }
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
            case .lobby: LobbyView()
            case .rules: RulesView()
            case .grimoire: GrimoireView()
            case .table: TableView()
            case .reveal(let r): RevealView(result: r)
            case .end(let why): EndView(why: why)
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
                    if let img = cardFace(card) ?? artImage(card.id) { Image(uiImage: img).resizable().scaledToFit().frame(maxHeight: 300).frame(maxWidth: .infinity) }
                    if let r = card.rank { serif("\(r) · \(card.hours ?? "")", 14, Ink.dim) }
                    if let l = card.lore { serif(l) }
                    if let d = card.d { serif(d) }
                    ForEach(card.abil ?? [], id: \.self) { a in serif("• \(a.n): \(a.d)") }
                    ForEach(card.cond ?? [], id: \.self) { c in serif((c.ok ? "✓ " : "✗ ") + c.t, 15, c.ok ? Ink.green : Ink.red) }
                    if let t = card.tale { serif(t, 14, Ink.dim).padding(.top, 6) }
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
                Button(tr("Học chơi (ván đầu có hướng dẫn)", "Learn to play (a guided first match)")) { game.newMatch(diff: 0, tutorial: true) }.buttonStyle(Pill())
                Button(tr("Chơi trực tuyến với người khác", "Play online against a person")) { game.showLobby() }.buttonStyle(Pill())
                Spacer().frame(height: 10)
                serif(tr("Đấu với máy", "Play the computer"), 18)
                ForEach(0..<4, id: \.self) { i in
                    Button { game.newMatch(diff: i) } label: {
                        VStack(alignment: .leading) {
                            Text(game.catalog?.diff[safe: i] ?? "\(i + 1)")
                            Text(game.catalog?.diffNote[safe: i] ?? "").font(.system(size: 13, design: .serif)).foregroundColor(Ink.dim)
                        }
                    }.buttonStyle(Pill())
                }
                Spacer().frame(height: 10)
                Button(tr("Sách luật", "Rules book")) { game.sound.play("page", volume: 0.6); game.screen = .rules }.buttonStyle(Pill())
                Button(tr("Sách Grimoire: 72 con quỷ", "The Grimoire: all 72 demons")) { game.sound.play("page", volume: 0.6); game.screen = .grimoire }.buttonStyle(Pill())
                Button(game.musicOn ? tr("Nhạc: bật", "Music: on") : tr("Nhạc: tắt", "Music: off")) { game.toggleMusic() }.buttonStyle(Pill())
                Button(game.sfxOn ? tr("Âm thanh: bật", "Sounds: on") : tr("Âm thanh: tắt", "Sounds: off")) { game.toggleSfx() }.buttonStyle(Pill())
                Button(Lang.current == "vi" ? "English" : "Tiếng Việt") { game.switchLanguage() }.buttonStyle(Pill())
            }.padding()
        }
    }
}

// ---------------------------------------------------------------- rules and grimoire

struct RulesView: View {
    @EnvironmentObject var game: Game
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                serif(tr("Sách luật", "Rules book"), 24, Ink.gold)
                ForEach(game.catalog?.rules ?? [], id: \.self) { pg in
                    Panel {
                        serif(pg.title, 17, Ink.gold)
                        ForEach(Array((pg.table ?? []).enumerated()), id: \.offset) { _, r in serif(r.joined(separator: ": "), 14) }
                        ForEach(Array((pg.steps ?? []).enumerated()), id: \.offset) { i, t in serif("\(i + 1). \(t)", 14) }
                        ForEach(Array((pg.list ?? []).enumerated()), id: \.offset) { _, r in serif(r.joined(separator: ": "), 14) }
                        ForEach(Array((pg.lines ?? []).enumerated()), id: \.offset) { _, t in serif("• " + t, 14) }
                    }
                }
                Button(tr("Về màn đầu", "Back to the title")) { game.showTitle() }.buttonStyle(Pill())
            }.padding()
        }
    }
}

struct GrimoireView: View {
    @EnvironmentObject var game: Game
    @State private var detail: Card?
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                serif(tr("Sách Grimoire", "The Grimoire"), 24, Ink.gold)
                serif(tr("Chạm một con quỷ để đọc chuyện về nó.", "Tap a demon to read its tale."), 14, Ink.dim)
                Button(tr("Về màn đầu", "Back to the title")) { game.showTitle() }.buttonStyle(Pill())
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 100), spacing: 4)], spacing: 6) {
                    ForEach(game.catalog?.demons ?? [], id: \.identity) { c in
                        CardTile(image: cardFace(c), caption: "\(c.rank ?? "") · \(c.hours ?? "")", color: c.tier == 3 ? Ink.gold : Ink.text)
                            .onTapGesture { game.sound.play("page", volume: 0.5); detail = c }
                    }
                }
            }.padding()
        }
        .sheet(item: $detail) { CardDetail(card: $0) }
    }
}

// ---------------------------------------------------------------- online lobby

struct LobbyView: View {
    @EnvironmentObject var game: Game
    @State private var code = ""
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                serif(tr("Chơi trực tuyến", "Play online"), 24, Ink.gold)
                serif(tr("Bạn đấu với một người thật qua máy chủ của game. Máy chủ chỉ giữ ván đang đánh, không lưu gì về bạn.",
                         "You play a real person through the game's own server. The server keeps only the match in progress and stores nothing about you."), 14, Ink.dim)
                serif(tr("Tên của bạn", "Your name"), 14)
                TextField("", text: $game.playerName).textFieldStyle(.roundedBorder).font(.system(.body, design: .serif))
                    .onChange(of: game.playerName) { v in if v.count > 20 { game.playerName = String(v.prefix(20)) } }
                Button(tr("Ghép nhanh với người đang chờ", "Quick match with whoever is waiting")) { game.go("quick") }.buttonStyle(Pill())
                Button(tr("Tạo phòng riêng (gửi mã cho bạn bè)", "Make a private room (send the code to a friend)")) { game.go("create") }.buttonStyle(Pill())
                serif(tr("Mã phòng bạn bè gửi", "The room code your friend sent"), 14)
                TextField("", text: $code).textFieldStyle(.roundedBorder).font(.system(.body, design: .serif))
                    .textInputAutocapitalization(.characters).autocorrectionDisabled()
                    .onChange(of: code) { v in if v.count > 6 { code = String(v.prefix(6)) } }
                Button(tr("Vào phòng", "Join the room")) { game.go("join", code: code.trimmingCharacters(in: .whitespaces).uppercased()) }.buttonStyle(Pill())
                if !game.lobbyStatus.isEmpty { serif(game.lobbyStatus, 15, Ink.gold) }
                if !game.roomCode.isEmpty { serif(tr("Mã phòng của bạn: ", "Your room code: ") + game.roomCode, 22, Ink.gold) }
                Spacer().frame(height: 10)
                Button(tr("Thôi, về màn đầu", "Never mind, back to the title")) { game.cancelLobby() }.buttonStyle(Pill())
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
                    if let g = game.guide { GuidePanel(step: g.step) }
                    HStack(alignment: .center, spacing: 10) {
                        ClockDial(hour: v.hour, next: v.nextHour ?? v.hour).frame(width: 72, height: 72)
                        VStack(alignment: .leading, spacing: 2) {
                            serif(hourName(v.hour) + tr(" · lượt \(v.turn)", " · turn \(v.turn)"), 20, Ink.gold)
                            serif(tr("Lượt sau: \(v.nextHour ?? 0) giờ", "Next turn: \(v.nextHour ?? 0):00"), 13, Ink.dim)
                            serif(tr("Giờ này gọi được: ", "Callable now: ") + (v.ranksNow ?? []).map { $0 + ", " }.joined() + tr("Hoàng tử và Bá tước (mọi giờ)", "Princes and Earls (any hour)"), 13, Ink.dim)
                        }
                    }
                    HPBar(who: tr("Bạn", "You"), side: v.me)
                    HPBar(who: game.online ? game.opName : tr("Địch", "Foe"), side: v.op)
                    if game.online { TurnTimer() }

                    Panel {
                        serif(game.online ? game.opName : tr("Phe địch", "The foe"), 15, Ink.gold)
                        serif(tr("Trên tay \(v.op.handCount) lá", "In hand: \(v.op.handCount) cards") + " · "
                              + tr("Ô vật phẩm: ", "Item slot: ") + ((v.op.items ?? []).isEmpty ? tr("trống", "empty") : tr("có một lá úp", "one card face down")) + " · "
                              + ((v.op.sealCd ?? 0) > 0 ? tr("Ấn nghỉ \(v.op.sealCd ?? 0) lượt", "Seal rests \(v.op.sealCd ?? 0) turns") : tr("Ấn sẵn sàng", "Seal ready")), 14)
                        if let sp = v.op.spirit { serif(spiritLine(sp), 14) }
                        if let seen = v.op.shown, !seen.isEmpty {
                            serif(tr("Bạn thấy trên tay địch:", "You can see in the foe's hand:"), 13, Ink.dim)
                            CardStrip {
                                ForEach(seen, id: \.identity) { c in CardTile(image: cardFace(c), caption: c.name, width: 84).onTapGesture { detail = c } }
                            }
                        }
                    }

                    Panel {
                        serif(tr("Bàn của bạn", "Your table") + " · " + (v.sealReady ? tr("Ấn Solomon sẵn sàng", "Solomon's Seal ready")
                              : tr("Ấn Solomon nghỉ \(v.me.sealCd ?? 0) lượt", "Solomon's Seal rests \(v.me.sealCd ?? 0) turns")), 15, Ink.gold)
                        ForEach(v.me.items ?? [], id: \.self) { it in
                            serif((it.name ?? "") + (it.active ? "" : tr(" (có hiệu lực từ lượt sau)", " (works from next turn)")), 14)
                        }
                        if let sp = v.me.spirit { serif(spiritLine(sp), 14) }
                        CardStrip {
                            ForEach(0..<v.me.slots, id: \.self) { k in slotTile(k) }
                            if let it = game.item {
                                CardTile(image: cardFace(it), caption: it.name).onTapGesture { if !game.waiting { game.item = nil } }
                            }
                        }
                        if !game.slots.isEmpty {
                            serif(tr("Chạm lá trên bàn để đổi chiêu, giữ lâu để rút về tay.", "Tap a card on the table to change its ability; hold it to take it back."), 12, Ink.dim)
                        }
                        ForEach(0..<v.me.slots, id: \.self) { k in slotRow(k, v) }
                        if let sp = game.spirit {
                            Button(tr("Tinh linh mới: ", "New familiar: ") + sp.name + " · " + (sp.abil?[safe: game.spAb]?.n ?? "") + tr("  (bấm đổi chiêu, giữ để rút về)", "  (tap to change, hold to take back)")) { game.cycleSpiritAbility() }
                                .buttonStyle(Pill())
                                .simultaneousGesture(LongPressGesture().onEnded { _ in if !game.waiting { game.spAb = game.view?.me.spirit?.ab ?? 0; game.spirit = nil } })
                        } else if let sp = v.me.spirit {
                            Button(tr("Chiêu của tinh linh: ", "Familiar's ability: ") + (sp.abil[safe: game.spAb]?.n ?? "")) { game.cycleSpiritAbility() }.buttonStyle(Pill())
                        }
                        ForEach(game.slots) { s in
                            ForEach(game.checks[s.card.uid] ?? [], id: \.self) { c in
                                serif((c.ok ? "✓ " : "✗ ") + s.card.name + ": " + c.t, 13, c.ok ? Ink.green : Ink.red)
                            }
                        }
                    }

                    if game.waiting {
                        serif(tr("Bạn đã xếp xong. Đang chờ ", "Your cards are down. Waiting for ") + game.opName + "…", 16, Ink.gold)
                    } else { HStack {
                        Button(game.swapMode ? tr("Thôi đổi", "Stop swapping") : tr("Đổi lá (còn \(v.swaps))", "Swap (\(v.swaps) left)")) {
                            game.swapMode = !game.swapMode && v.swaps > 0
                        }.buttonStyle(Pill()).disabled(v.swaps <= 0 && !game.swapMode)
                        Button(tr("Lật bài", "Reveal")) { game.reveal() }.buttonStyle(Pill())
                    } }

                    serif(game.swapMode ? tr("Bấm một lá để đổi nó lấy lá mới", "Tap a card to swap it for a new one")
                          : tr("Bấm lá để đặt ra bàn · giữ lâu để xem kỹ", "Tap a card to lay it · hold to read it"), 14, Ink.dim)
                    CardStrip {
                        ForEach(game.handLeft, id: \.identity) { c in
                            CardTile(image: cardFace(c), caption: handCaption(c), color: handColor(c), width: 104)
                                .onTapGesture { game.tapHand(c) }
                                .onLongPressGesture { detail = c }
                        }
                    }
                    Spacer().frame(height: 12)
                    Button(game.online ? tr("Bỏ cuộc", "Give up") : tr("Bỏ ván, về màn đầu", "Leave the match")) { askLeave = true }.buttonStyle(Pill())
                }.padding()
            }
            .sheet(item: $detail) { CardDetail(card: $0) }
            .confirmationDialog(game.online ? tr("Bỏ cuộc trận này? Đối thủ sẽ được tính thắng.", "Give up this match? Your opponent will be given the win.") : tr("Bỏ ván này?", "Leave this match?"),
                                isPresented: $askLeave, titleVisibility: .visible) {
                Button(game.online ? tr("Bỏ cuộc", "Give up") : tr("Bỏ ván", "Leave"), role: .destructive) { game.leave() }
                Button(tr("Ở lại", "Stay"), role: .cancel) {}
            }
        }
    }

    @ViewBuilder func slotRow(_ k: Int, _ v: GameView) -> some View {
        if k < game.slots.count {
            let s = game.slots[k]
            let a = s.card.abil?[safe: s.ab]
            let aim = a?.targeted == true ? tr(" → ô địch \(s.tgt + 1)", " → foe slot \(s.tgt + 1)") : ""
            serif("\(k + 1). \(s.card.name) · \(a?.n ?? "")\(aim): \(a?.d ?? "")", 13)
            if v.sealReady && (game.sealable.contains(s.card.uid) || s.seal) {
                Button(s.seal ? tr("✦ Ấn Solomon đang giữ con này (bấm để bỏ)", "✦ Solomon's Seal binds this one (tap to let go)")
                       : tr("Dùng Ấn Solomon cho con này", "Use Solomon's Seal on this one")) { game.toggleSeal(k) }.buttonStyle(Pill())
            }
        }
    }

    /// A slot on the table: the demon laid there with its ability under it, or an empty frame.
    @ViewBuilder func slotTile(_ k: Int) -> some View {
        if k < game.slots.count {
            let s = game.slots[k]
            let a = s.card.abil?[safe: s.ab]
            let cap = (a?.n ?? "") + (a?.targeted == true ? tr(" → ô \(s.tgt + 1)", " → slot \(s.tgt + 1)") : "") + (s.seal ? " ✦" : "")
            CardTile(image: cardFace(s.card), caption: cap, color: s.seal ? Ink.gold : Ink.text)
                .onTapGesture { game.cycleAbility(k) }
                .onLongPressGesture { game.takeBack(k) }
        } else {
            CardTile(image: nil, caption: tr("Ô trống", "Empty slot"), color: Ink.dim)
        }
    }
}

// ---------------------------------------------------------------- card faces

private let faceCache = NSCache<NSString, UIImage>()

/// A card's face, the same picture the web game draws (native/render-cards.js). A familiar's card carries
/// its name, so it has one picture per language.
func cardFace(_ c: Card) -> UIImage? {
    let name = c.id.hasPrefix("sp_") ? "\(c.id).\(Lang.current)" : c.id
    if let im = faceCache.object(forKey: name as NSString) { return im }
    guard let url = Bundle.main.url(forResource: name, withExtension: "jpg", subdirectory: "cards"), let im = UIImage(contentsOfFile: url.path) else { return nil }
    faceCache.setObject(im, forKey: name as NSString)
    return im
}

/// A card picture with a short line under it; no picture draws an empty frame (a free slot).
struct CardTile: View {
    let image: UIImage?
    let caption: String
    var color: Color = Ink.text
    var width: CGFloat = 100
    var body: some View {
        VStack(spacing: 2) {
            Group {
                if let image { Image(uiImage: image).resizable().scaledToFit() }
                else { RoundedRectangle(cornerRadius: 8).fill(Color(red: 24 / 255, green: 16 / 255, blue: 10 / 255))
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(red: 90 / 255, green: 66 / 255, blue: 40 / 255))) }
            }
            .frame(width: width, height: width * 1.4)
            Text(caption).font(.system(size: 12, design: .serif)).foregroundColor(color)
                .lineLimit(2).multilineTextAlignment(.center).frame(width: width)
        }
        .padding(3)
        .contentShape(Rectangle())
    }
}

/// A row of cards that scrolls sideways when it doesn't fit.
struct CardStrip<Content: View>: View {
    let content: Content
    init(@ViewBuilder _ c: () -> Content) { content = c() }
    var body: some View { ScrollView(.horizontal, showsIndicators: false) { HStack(alignment: .top, spacing: 2) { content } } }
}

func handCaption(_ c: Card) -> String {
    switch c.kind {
    case "demon": return (c.canCall ? "✓ " : "✗ ") + (c.rank ?? "")
    case "spirit": return tr("Tinh linh", "Familiar")
    default: return c.name
    }
}
func handColor(_ c: Card) -> Color { c.kind == "demon" ? (c.canCall ? Ink.green : Ink.red) : Ink.text }

/// "You 24/30" over a bar that empties as the side loses HP, then its statuses.
struct HPBar: View {
    let who: String
    let side: Side
    var body: some View {
        let hp = max(0, side.hp), mx = max(1, side.maxHp)
        VStack(alignment: .leading, spacing: 3) {
            serif("\(who)  \(hp)/\(mx)\(statusLine(side))", 15)
            GeometryReader { g in
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 4).fill(Color(red: 40 / 255, green: 22 / 255, blue: 16 / 255))
                    RoundedRectangle(cornerRadius: 4).fill(Color(red: hp * 3 <= mx ? 196 / 255 : 176 / 255, green: hp * 3 <= mx ? 64 / 255 : 46 / 255, blue: 40 / 255))
                        .frame(width: g.size.width * CGFloat(min(hp, mx)) / CGFloat(mx))
                    RoundedRectangle(cornerRadius: 4).stroke(Color(red: 90 / 255, green: 66 / 255, blue: 40 / 255))
                }
            }.frame(height: 10)
        }
    }
}

/// The 24-hour dial: day and night on the rim, a hand on the hour, a dot where the next turn falls.
struct ClockDial: View {
    let hour: Int
    let next: Int
    private func point(_ h: Int, _ r: CGFloat, _ c: CGPoint) -> CGPoint {
        let a = Double(h * 15 - 90) * .pi / 180  // 0h at the top, a full turn in 24 hours
        return CGPoint(x: c.x + CGFloat(cos(a)) * r, y: c.y + CGFloat(sin(a)) * r)
    }
    var body: some View {
        Canvas { ctx, size in
            let c = CGPoint(x: size.width / 2, y: size.height / 2), r = min(size.width, size.height) / 2 - 3
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(Color(red: 28 / 255, green: 22 / 255, blue: 40 / 255)))
            var day = Path(); day.move(to: c)
            day.addArc(center: c, radius: r, startAngle: .degrees(0), endAngle: .degrees(180), clockwise: false) // 6h to 18h
            ctx.fill(day, with: .color(Color(red: 92 / 255, green: 70 / 255, blue: 34 / 255)))
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - r * 0.72, y: c.y - r * 0.72, width: 1.44 * r, height: 1.44 * r)), with: .color(Ink.bg))
            ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(Color(red: 184 / 255, green: 137 / 255, blue: 46 / 255)), lineWidth: 2)
            for h in stride(from: 0, to: 24, by: 3) {
                var t = Path(); t.move(to: point(h, r * (h % 6 == 0 ? 0.78 : 0.86), c)); t.addLine(to: point(h, r, c))
                ctx.stroke(t, with: .color(Color(red: 184 / 255, green: 137 / 255, blue: 46 / 255)), lineWidth: 2)
            }
            var hand = Path(); hand.move(to: c); hand.addLine(to: point(hour, r * 0.9, c))
            ctx.stroke(hand, with: .color(Ink.gold), lineWidth: 4)
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - 4, y: c.y - 4, width: 8, height: 8)), with: .color(Ink.gold))
            let n = point(next, r * 0.86, c)
            ctx.fill(Path(ellipseIn: CGRect(x: n.x - 4, y: n.y - 4, width: 8, height: 8)), with: .color(Ink.text))
        }
    }
}


func spiritLine(_ sp: Spirit) -> String { tr("Tinh linh \(sp.name), còn \(sp.left) lượt", "Familiar: \(sp.name), \(sp.left) turns left") }

func statusLine(_ s: Side) -> String {
    let names: [(String, String)] = [("wound", tr("Vết thương", "Wound")), ("sick", tr("Bệnh", "Sick")), ("courage", tr("Dũng cảm", "Courage")), ("fear", tr("Sợ hãi", "Fear"))]
    let on: [String] = names.compactMap { key, name in
        guard let st = s.st?[key] else { return nil }
        let left = st.left ?? 0
        return name + ((st.wait ?? 0) > 0 ? tr(" từ lượt sau", " from next turn") : tr(" \(left) lượt", left == 1 ? " 1 turn" : " \(left) turns"))
    }
    return on.isEmpty ? "" : "  (" + on.joined(separator: ", ") + ")"
}

func hourName(_ h: Int) -> String {
    let part = h >= 5 && h < 11 ? tr("sáng", "morning") : h >= 11 && h < 13 ? tr("trưa", "noon") : h >= 13 && h < 18 ? tr("chiều", "afternoon") : tr("đêm", "night")
    return tr("\(h) giờ \(part)", "\(h):00, \(part)")
}

/// The lesson's panel over the table.
struct GuidePanel: View {
    @EnvironmentObject var game: Game
    let step: Guide.Step
    var body: some View {
        Panel {
            serif(step.text, 15)
            HStack {
                if step.wait == .none { Button(step.last ? tr("Hiểu rồi", "Got it") : tr("Tiếp", "Next")) { game.guideNext() }.buttonStyle(Pill()) }
                if !step.last { Button(tr("Bỏ hướng dẫn", "Skip the lesson")) { game.skipGuide() }.buttonStyle(Pill()) }
            }
        }
    }
}

/// Online: the seconds left to lay cards, and what the other side is doing.
struct TurnTimer: View {
    @EnvironmentObject var game: Game
    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { ctx in
            let left = max(0, Int(game.deadline.timeIntervalSince(ctx.date)))
            let s = !game.opAway.isEmpty ? game.opAway
                : (game.waiting ? "" : tr("Còn \(left) giây để xếp bài", "\(left) seconds to lay your cards"))
                  + (game.opReady ? tr(" · đối thủ đã xếp xong", " · your opponent is ready") : "")
            serif(s, 14, Ink.gold)
        }
    }
}

extension Array { subscript(safe i: Int) -> Element? { indices.contains(i) ? self[i] : nil } }

// ---------------------------------------------------------------- the reveal

struct RevealView: View {
    @EnvironmentObject var game: Game
    let result: RevealResult
    @State private var shown = 0

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                serif(tr("Lượt \(result.turnPlayed): lật bài", "Turn \(result.turnPlayed): the reveal"), 20, Ink.gold)
                ForEach(0..<2, id: \.self) { s in
                    serif(playsLine(s), 15)
                    if let p = result.plays[safe: s], !p.isEmpty {
                        CardStrip {
                            ForEach(Array(p.enumerated()), id: \.offset) { _, c in
                                CardTile(image: cardFace(c), caption: (c.abil?[safe: c.ab ?? 0]?.n ?? "") + (c.failed == true ? tr(" · phản chủ", " · backlash") : ""),
                                         color: c.failed == true ? Ink.red : Ink.text, width: 84)
                            }
                        }
                    }
                }
                ForEach(Array(result.log.prefix(shown).enumerated()), id: \.offset) { _, e in
                    Panel {
                        serif((e.s == 0 ? tr("Bạn · ", "You · ") : foeName + " · ") + e.title, 14, e.s == 0 ? Ink.gold : Ink.red)
                        serif(e.txt, 14)
                        if let hp = e.hp, hp.count == 2 { serif(tr("Máu: bạn \(hp[0]), địch \(hp[1])", "HP: you \(hp[0]), foe \(hp[1])"), 12, Ink.dim) }
                    }
                }
                if shown < result.log.count {
                    Button(tr("Xem hết", "Show all")) { shown = result.log.count }.buttonStyle(Pill())
                } else if result.view.phase == "end" {
                    Button(tr("Xem kết quả", "See the result")) { game.showEnd(nil) }.buttonStyle(Pill())
                } else {
                    Button(tr("Sang lượt sau", "Next turn")) { game.nextTurn() }.buttonStyle(Pill())
                }
            }.padding()
        }
        .task(id: result.turnPlayed) {
            shown = 0
            // a King who answered the call rings the bell and speaks
            if let king = result.plays.first?.first(where: { $0.tier == 3 && $0.failed != true }) {
                game.sound.play("kingbell", volume: 0.9); game.sound.play("voice_" + king.id, volume: 1)
            }
            try? await Task.sleep(nanoseconds: 600_000_000)
            while shown < result.log.count {
                if Task.isCancelled { return }
                game.sound.play(result.log[shown].sfx, volume: 0.7)
                shown += 1
                try? await Task.sleep(nanoseconds: 700_000_000)
            }
        }
    }

    var foeName: String { game.online ? game.opName : tr("Địch", "Foe") }

    func playsLine(_ s: Int) -> String {
        let p = result.plays[safe: s] ?? []
        let who = s == 0 ? tr("Bạn gọi", "You call") : foeName + tr(" gọi", " calls")
        if p.isEmpty { return who + ": " + tr("không ai", "no one") }
        return who + ": " + p.map { c in
            let a = c.abil?[safe: c.ab ?? 0]?.n ?? ""
            return "\(c.name) (\(a))" + (c.failed == true ? tr(" · phản chủ!", " · turns on its caller!") : "")
        }.joined(separator: ", ")
    }
}

struct EndView: View {
    @EnvironmentObject var game: Game
    let why: String?
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                if let why { serif(why, 15, Ink.dim) }
                let r = game.view?.result
                serif(r == "win" ? tr("Bạn thắng.", "You win.") : r == "lose" ? tr("Bạn đã gục.", "You have fallen.") : tr("Cả hai cùng gục.", "Both of you fall."), 26, Ink.gold)
                if game.online {
                    if !game.rematch.isEmpty { serif(game.rematch, 15) }
                    Button(tr("Đấu lại với người này", "Play this person again")) { game.askRematch() }.buttonStyle(Pill())
                } else {
                    Button(tr("Đánh ván mới", "New match")) { game.newMatch(diff: game.lastDiff) }.buttonStyle(Pill())
                }
                Button(tr("Về màn đầu", "Back to the title")) { game.showTitle() }.buttonStyle(Pill())
            }.padding()
        }
    }
}
