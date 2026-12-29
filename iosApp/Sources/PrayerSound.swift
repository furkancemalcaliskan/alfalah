import AVFoundation
import Foundation

struct ImportedPrayerSound: Sendable {
    let file: String
    let name: String

    private static let prefix = "alfalah-prayer-"
    private static var directory: URL {
        URL.libraryDirectory.appendingPathComponent("Sounds", isDirectory: true)
    }

    var url: URL { Self.directory.appendingPathComponent(file) }
    var isAvailable: Bool {
        file.hasPrefix(Self.prefix) && !file.contains("/") && FileManager.default.fileExists(atPath: url.path)
    }

    private enum ImportError: Error { case invalidAudio }

    static func prepare(_ source: URL, at temporary: URL) throws {
        let accessed = source.startAccessingSecurityScopedResource()
        defer { if accessed { source.stopAccessingSecurityScopedResource() } }

        let input = try AVAudioFile(forReading: source)
        let format = input.processingFormat
        guard format.sampleRate > 0, (1...2).contains(format.channelCount), input.length > 0,
              let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: 8192) else {
            throw ImportError.invalidAudio
        }
        let output = try AVAudioFile(forWriting: temporary, settings: [
            AVFormatIDKey: kAudioFormatLinearPCM,
            AVSampleRateKey: format.sampleRate,
            AVNumberOfChannelsKey: Int(format.channelCount),
            AVLinearPCMBitDepthKey: 16
        ], commonFormat: format.commonFormat, interleaved: format.isInterleaved)

        // Notification sounds must be shorter than 30 seconds.
        var remaining = min(input.length, AVAudioFramePosition(format.sampleRate * 29))
        while remaining > 0 {
            try input.read(into: buffer, frameCount: AVAudioFrameCount(min(remaining, 8192)))
            guard buffer.frameLength > 0 else { break }
            try output.write(from: buffer)
            remaining -= AVAudioFramePosition(buffer.frameLength)
        }
        guard output.framePosition > 0 else { throw ImportError.invalidAudio }
    }

    static func install(_ temporary: URL, name: String) throws -> ImportedPrayerSound {
        let sound = ImportedPrayerSound(file: prefix + UUID().uuidString + ".caf", name: name)
        let manager = FileManager.default
        try manager.createDirectory(at: directory, withIntermediateDirectories: true)
        try manager.moveItem(at: temporary, to: sound.url)
        return sound
    }

    static func removeUnused(keeping selected: String?) {
        let manager = FileManager.default
        guard let files = try? manager.contentsOfDirectory(at: directory, includingPropertiesForKeys: nil) else { return }
        for url in files where url.lastPathComponent.hasPrefix(prefix) && url.lastPathComponent != selected {
            try? manager.removeItem(at: url)
        }
    }
}
