import AVFoundation
import Foundation

/// Shuffle sound and ambient music. The audio files are optional: drop `shuffle.m4a` and
/// `ambient.m4a` (royalty-free) into the Resources folder and they are picked up automatically.
@MainActor
final class SoundService {
    static let shared = SoundService()

    private var effectPlayer: AVAudioPlayer?
    private var musicPlayer: AVAudioPlayer?

    private init() {
        // Ambient sound: mixes with other audio and respects the silent switch.
        try? AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
    }

    func playShuffle(enabled: Bool) {
        guard enabled, let player = makePlayer(named: "shuffle") else { return }
        effectPlayer = player
        player.volume = 0.6
        player.play()
    }

    func setMusic(enabled: Bool) {
        if enabled {
            if musicPlayer == nil {
                musicPlayer = makePlayer(named: "ambient")
                musicPlayer?.numberOfLoops = -1
                musicPlayer?.volume = 0.25
            }
            musicPlayer?.play()
        } else {
            musicPlayer?.pause()
        }
    }

    private func makePlayer(named name: String) -> AVAudioPlayer? {
        guard let url = Bundle.main.url(forResource: name, withExtension: "m4a")
            ?? Bundle.main.url(forResource: name, withExtension: "mp3") else { return nil }
        return try? AVAudioPlayer(contentsOf: url)
    }
}
