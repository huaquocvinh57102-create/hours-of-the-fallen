import Foundation

/// Online play through the game's own server (server.js on Render). The server holds the match and sends each
/// player only what they may see; this class wakes the server, opens the socket, says hello with the seat token
/// (so a dropped line can take its seat back) and hands every message to the game on the main queue.
final class Net {
    static let server = "https://hours-of-the-fallen.onrender.com"

    var onMessage: (([String: Any]) -> Void)?
    var onStatus: ((String) -> Void)?   // "waking", "open", "lost", "error"

    private let session = URLSession(configuration: .default)
    private var ws: URLSessionWebSocketTask?
    private(set) var isOpen = false
    private var wanted = false
    private var token = "", name = "", lang = "vi"
    private var retry = 0
    private var pingTimer: Timer?

    /// Wake the server (a free host sleeps when idle and takes up to a minute), then open the socket.
    func connect(name: String, lang: String) {
        self.name = name; self.lang = lang; wanted = true
        if isOpen { hello(); return }
        onStatus?("waking")
        wake(started: Date())
    }

    private func wake(started: Date) {
        guard wanted, let url = URL(string: Net.server + "/healthz") else { return }
        var req = URLRequest(url: url); req.timeoutInterval = 20
        session.dataTask(with: req) { [weak self] data, _, _ in
            DispatchQueue.main.async {
                guard let self, self.wanted else { return }
                let body = data.flatMap { String(data: $0, encoding: .utf8) }?.trimmingCharacters(in: .whitespacesAndNewlines)
                if body == "hotf-ok" { self.openSocket(); return }
                if Date().timeIntervalSince(started) > 100 { self.onStatus?("error"); return }
                DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) { self.wake(started: started) }
            }
        }.resume()
    }

    private func openSocket() {
        guard let url = URL(string: Net.server.replacingOccurrences(of: "https://", with: "wss://") + "/ws") else { return }
        let task = session.webSocketTask(with: url)
        ws = task
        task.resume()
        receive(task)
        // URLSession says nothing when the socket opens; a ping that comes back means it is up.
        task.sendPing { [weak self] err in
            DispatchQueue.main.async {
                guard let self, task === self.ws else { return }
                if err != nil { self.dropped(task); return }
                self.isOpen = true; self.retry = 0; self.hello(); self.onStatus?("open")
                self.pingTimer?.invalidate()
                self.pingTimer = Timer.scheduledTimer(withTimeInterval: 25, repeats: true) { [weak self] _ in
                    task.sendPing { e in if e != nil { DispatchQueue.main.async { self?.dropped(task) } } }
                }
            }
        }
    }

    private func receive(_ task: URLSessionWebSocketTask) {
        task.receive { [weak self] r in
            DispatchQueue.main.async {
                guard let self, task === self.ws else { return }
                switch r {
                case .failure: self.dropped(task)
                case .success(let msg):
                    var text: String?
                    switch msg { case .string(let s): text = s; case .data(let d): text = String(data: d, encoding: .utf8); @unknown default: break }
                    if let text, let d = text.data(using: .utf8), let m = (try? JSONSerialization.jsonObject(with: d)) as? [String: Any] {
                        if m["t"] as? String == "welcome", let t = m["token"] as? String { self.token = t }
                        self.onMessage?(m)
                    }
                    self.receive(task)
                }
            }
        }
    }

    private func dropped(_ task: URLSessionWebSocketTask) {
        guard task === ws else { return }
        isOpen = false; ws = nil; pingTimer?.invalidate(); pingTimer = nil
        task.cancel(with: .goingAway, reason: nil)
        guard wanted else { return }
        onStatus?("lost")
        // try to take the seat back: the server keeps it a while for a player whose line dropped
        let wait = min(5.0, 1.0 + Double(retry)); retry += 1
        DispatchQueue.main.asyncAfter(deadline: .now() + wait) { [weak self] in
            guard let self, self.wanted, !self.isOpen, self.ws == nil else { return }
            self.openSocket()
        }
    }

    private func hello() { send(["t": "hello", "name": name, "token": token, "lang": lang]) }

    func send(_ m: [String: Any]) {
        guard isOpen, let ws, let d = try? JSONSerialization.data(withJSONObject: m), let s = String(data: d, encoding: .utf8) else { return }
        ws.send(.string(s)) { _ in }
    }
    func send(_ type: String) { send(["t": type]) }

    /// Leave online play: tell the server (it ends any match as a surrender) and close the line.
    func close() {
        wanted = false
        if let ws, isOpen, let d = try? JSONSerialization.data(withJSONObject: ["t": "leave"]), let s = String(data: d, encoding: .utf8) {
            ws.send(.string(s)) { _ in ws.cancel(with: .normalClosure, reason: nil) }
        } else { ws?.cancel(with: .normalClosure, reason: nil) }
        ws = nil; isOpen = false; pingTimer?.invalidate(); pingTimer = nil
    }
}
