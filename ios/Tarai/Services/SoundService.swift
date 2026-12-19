import AVFoundation
import Foundation

/// Card sounds and ambient music. The files in Resources/Sounds are synthesised by
/// `tools/make_sounds.py`, so they carry no third-party licence.
@MainActor
final class SoundService {
    static let shared = SoundService()

    private var effectPlayer: AVAudioPlayer?
    private var musicPlayer: AVAudioPlayer?

    /// UI tests pass -muteSounds so test runs on the Mac stay silent.
    private let isMuted = ProcessInfo.processInfo.arguments.contains("-muteSounds")

    private init() {
        // Ambient sound: mixes with other audio and respects the silent switch.
        try? AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
    }

    private var flipPlayer: AVAudioPlayer?

    func playShuffle(enabled: Bool) {
        guard enabled, !isMuted, let player = makePlayer(named: "shuffle") else { return }
        effectPlayer = player
        player.volume = 0.09  // Ivan, 19.12: several cuts, then quieter and more magical
        // The transition chime starts as the reading screen opens; let it bloom first.
        player.play(atTime: player.deviceCurrentTime + 0.45)
    }

    /// Plays when a card is turned face up. Flips can follow each other quickly, so the
    /// player is reused and restarted instead of stacking overlapping copies.
    func playFlip(enabled: Bool) {
        guard enabled, !isMuted else { return }
        if flipPlayer == nil {
            flipPlayer = makePlayer(named: "flip")
            flipPlayer?.volume = 0.074  // Ivan, 19.12: original sound back at half its last volume (0.147)
            flipPlayer?.prepareToPlay()
        }
        flipPlayer?.currentTime = 0
        flipPlayer?.play()
    }

    /// A soft shimmer when moving to a main screen.
    func playChime(enabled: Bool) {
        guard enabled, !isMuted, let player = makePlayer(named: "chime") else { return }
        chimePlayer = player
        player.volume = 0.07  // Ivan, 19.12: longer and quieter, calm rather than a doorbell
        player.play()
    }

    private var chimePlayer: AVAudioPlayer?

    func setMusic(enabled: Bool) {
        if enabled && !isMuted {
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
