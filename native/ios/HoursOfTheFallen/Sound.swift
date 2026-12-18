import AVFoundation
import Foundation

/// Music and sounds, the same files the web game plays (public/assets/music and sfx, copied into the app).
/// The rules pick which one (the "music" field of a view, the "sfx" of a reveal line); this only plays them.
/// Music and sounds can each be turned off; the choice stays on the phone.
final class Sound {
    private var players: [String: AVAudioPlayer] = [:]
    private var music: AVAudioPlayer?
    private(set) var track: String?
    private var paused = false

    init() {
        try? AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
    }

    var musicOn: Bool {
        get { UserDefaults.standard.object(forKey: "hotf.music") as? Bool ?? true }
        set { UserDefaults.standard.set(newValue, forKey: "hotf.music"); if newValue { let t = track; track = nil; play(music: t) } else { stopMusic() } }
    }
    var sfxOn: Bool {
        get { UserDefaults.standard.object(forKey: "hotf.sfx") as? Bool ?? true }
        set { UserDefaults.standard.set(newValue, forKey: "hotf.sfx") }
    }

    /// A short sound by its file name in sfx/, without .mp3. Unknown names stay silent.
    func play(_ name: String?, volume: Float = 0.8) {
        guard sfxOn, let name, !name.isEmpty else { return }
        if players[name] == nil, let url = Bundle.main.url(forResource: name, withExtension: "mp3", subdirectory: "sfx") {
            players[name] = try? AVAudioPlayer(contentsOf: url)
            players[name]?.prepareToPlay()
        }
        guard let p = players[name] else { return }
        p.volume = volume
        p.currentTime = 0
        p.play()
    }

    /// Loops a track from music/ ("title", "day", "night", "kings"); the same track keeps playing.
    func play(music name: String?) {
        guard let name else { return }
        if name == track && music != nil { return }
        track = name
        stopMusic()
        guard musicOn, !paused, let url = Bundle.main.url(forResource: name, withExtension: "mp3", subdirectory: "music") else { return }
        music = try? AVAudioPlayer(contentsOf: url)
        music?.numberOfLoops = -1
        music?.volume = 0.55
        music?.play()
    }

    private func stopMusic() { music?.stop(); music = nil }

    /// The app goes to the background: silence; back to the front: the same track again.
    func pause() { paused = true; stopMusic() }
    func resume() { paused = false; let t = track; track = nil; play(music: t) }
}
