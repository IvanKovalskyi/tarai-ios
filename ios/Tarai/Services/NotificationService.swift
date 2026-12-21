import Foundation
import UserNotifications

/// The optional morning reminder for the card of the day. A local notification, no server needed.
enum NotificationService {
    private static let identifier = "card-of-the-day"

    /// Asks for permission if needed and schedules the daily reminder. Returns false if denied.
    static func enableDailyReminder(hour: Int = 9, minute: Int = 0) async -> Bool {
        let center = UNUserNotificationCenter.current()
        let granted = (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
        guard granted else { return false }

        let content = UNMutableNotificationContent()
        content.title = String(localized: "Your card of the day is waiting")
        content.body = String(localized: "Take a moment and turn it over.")
        content.sound = .default

        var time = DateComponents()
        time.hour = hour
        time.minute = minute
        let trigger = UNCalendarNotificationTrigger(dateMatching: time, repeats: true)
        center.removePendingNotificationRequests(withIdentifiers: [identifier])
        do {
            try await center.add(UNNotificationRequest(identifier: identifier, content: content, trigger: trigger))
            return true
        } catch {
            return false
        }
    }

    static func disableDailyReminder() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [identifier])
    }
}
