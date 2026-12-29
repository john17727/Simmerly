import AVFoundation
import UserNotifications

/// A finished timer's sound for a cook who didn't allow notifications. With them allowed, the
/// notification plays the same file, also while the app is open.
@MainActor
enum CookTimerSound {
    private static var player: AVAudioPlayer?

    static func playIfNotificationsAreOff() {
        UNUserNotificationCenter.current().getNotificationSettings { @Sendable settings in
            let status = settings.authorizationStatus
            guard status == .denied || status == .notDetermined else { return }
            Task { @MainActor in play() }
        }
    }

    static func stop() {
        player?.stop()
        player = nil
    }

    private static func play() {
        guard let url = Bundle.main.url(forResource: "cook_timer", withExtension: "wav") else { return }
        // Like a notification: over the cook's music, and quiet when the phone is set to silent.
        try? AVAudioSession.sharedInstance().setCategory(.ambient)
        player = try? AVAudioPlayer(contentsOf: url)
        player?.play()
    }
}
