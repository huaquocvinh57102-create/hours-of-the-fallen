import Foundation
import JavaScriptCore

/// The game's rules, run in JavaScriptCore from hotf-core.js (built from public/index.html).
/// One thread owns the JavaScript engine; every call goes through it, and the answer comes back on the
/// main queue. The calls are the ones in native/core/api.js: newMatch, view, swap, check, reveal, card, catalog.
/// A queue of jobs served by one long-lived thread (JavaScriptCore contexts like to stay on one thread).
private final class JobQueue {
    private var jobs: [() -> Void] = []
    private let lock = NSCondition()
    private var open = true

    func add(_ job: @escaping () -> Void) { lock.lock(); jobs.append(job); lock.signal(); lock.unlock() }
    func close() { lock.lock(); open = false; lock.signal(); lock.unlock() }
    func next() -> (() -> Void)? {
        lock.lock(); defer { lock.unlock() }
        while jobs.isEmpty && open { lock.wait() }
        return jobs.isEmpty ? nil : jobs.removeFirst()
    }
}

/// Holds the engine; lives on the queue's thread only.
private final class Engine { var ctx: JSContext? }

final class GameCore {
    private let queue = JobQueue()
    private let engine = Engine()

    init(lang: String) {
        let q = queue
        let thread = Thread { while let job = q.next() { job() } }
        // The computer opponent thinks deep (Expert): give the engine's thread a roomy stack.
        thread.stackSize = 64 * 1024 * 1024
        thread.name = "hotf-js"
        thread.start()
        let engine = self.engine
        queue.add {
            let c = JSContext()!
            c.exceptionHandler = { _, e in NSLog("hotf-core: %@", e?.toString() ?? "?") }
            c.evaluateScript("globalThis.HOTF_LANG = \(GameCore.quote(lang));")
            if let url = Bundle.main.url(forResource: "hotf-core", withExtension: "js"),
               let code = try? String(contentsOf: url, encoding: .utf8) {
                c.evaluateScript(code, withSourceURL: url)
            }
            engine.ctx = c
        }
    }

    deinit { queue.close() }

    private func run(_ job: @escaping () -> Void) { queue.add(job) }

    /// Calls HOTF.call(name, args) and hands the JSON answer (as Data) to `done` on the main queue.
    func call(_ name: String, _ args: [String: Any] = [:], done: @escaping (Data) -> Void) {
        let argJson = (try? JSONSerialization.data(withJSONObject: args)).flatMap { String(data: $0, encoding: .utf8) } ?? "{}"
        let engine = self.engine
        run {
            var out = "{\"error\":\"the rules did not load\"}"
            if let c = engine.ctx, let r = c.evaluateScript("HOTF.call(\(GameCore.quote(name)), \(GameCore.quote(argJson)))"), r.isString {
                out = r.toString()
            }
            let data = Data(out.utf8)
            DispatchQueue.main.async { done(data) }
        }
    }

    /// The same call, decoded into `T` (or an error message from the rules).
    func call<T: Decodable>(_ name: String, _ args: [String: Any] = [:], as type: T.Type, done: @escaping (Result<T, CoreError>) -> Void) {
        call(name, args) { data in
            if let e = try? JSONDecoder().decode(CoreError.self, from: data), !e.error.isEmpty { done(.failure(e)); return }
            do { done(.success(try JSONDecoder().decode(T.self, from: data))) }
            catch { done(.failure(CoreError(error: String(describing: error)))) }
        }
    }

    static func quote(_ s: String) -> String {
        let d = try! JSONSerialization.data(withJSONObject: [s])
        let a = String(data: d, encoding: .utf8)!
        return String(a.dropFirst().dropLast())
    }
}

struct CoreError: Decodable, Error { var error: String }
