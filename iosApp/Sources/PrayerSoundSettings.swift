import AlFalah
import AVFoundation
import SwiftUI
import UniformTypeIdentifiers

struct PrayerSoundSettings: View {
    @ObservedObject var model: FalahModel
    @State private var showing = false
    @State private var choosing = false
    @Environment(\.falahColors) private var colors
    @Environment(\.scenePhase) private var scene
    @State private var importing = false
    @State private var failed = false
    @State private var player: AVAudioPlayer?
    @State private var previewTask: Task<Void, Never>?

    private var text: AppText { model.text }
    private var sound: ImportedPrayerSound? { model.preferences.prayerSound }

    var body: some View {
        Button { showing = true } label: {
            FalahSettingsLabel(
                title: text.get(key: "defaultSound"), subtitle: sound?.name ?? text.get(key: "soundSystemDefault"),
                trailing: true
            )
        }
        .buttonStyle(.plain)
        .sheet(isPresented: $showing, onDismiss: stopPreview) {
            ScrollView {
                VStack(alignment: .leading, spacing: 8) {
                    Text(text.get(key: "defaultSound")).font(.title2).accessibilityAddTraits(.isHeader)
                    Button(text.get(key: "soundChooseFile")) {
                        stopPreview()
                        choosing = true
                    }
                    .disabled(importing)
                    .frame(minHeight: 44)
                    if importing { ProgressView() }
                    if failed || sound?.isAvailable == false {
                        Text(text.get(key: "soundUnavailable")).foregroundStyle(.secondary)
                    }
                    soundRow(text.get(key: "soundSystemDefault"), custom: false)
                    if let sound { soundRow(sound.name, custom: true) }
                    Text(text.get(key: "iosSoundLimit")).font(.footnote).foregroundStyle(.secondary)
                }
                .padding(20)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(colors.card.ignoresSafeArea())
            .presentationDragIndicator(.visible)
            .presentationDetents([.medium, .large])
            .fileImporter(isPresented: $choosing, allowedContentTypes: [.audio]) { result in
                switch result {
                case .success(let url): importSound(url)
                case .failure: failed = true
                }
            }
        }
        .onChange(of: scene) { phase in
            if phase != .active { stopPreview() }
        }
    }

    private func soundRow(_ title: String, custom: Bool) -> some View {
        HStack(spacing: 8) {
            FalahSettingsChoice(title, selected: custom ? sound != nil : sound == nil) {
                stopPreview()
                if !custom { model.update { $0.prayerSound = nil } }
                failed = false
                showing = false
            }
            .disabled(importing)
            Button(text.get(key: custom && player != nil ? "stopSoundPreview" : "playSoundPreview")) {
                if custom {
                    if player == nil { playPreview() }
                    else { stopPreview() }
                } else {
                    stopPreview()
                    Task { failed = !(await model.previewDefaultNotificationSound()) }
                }
            }
            .font(.subheadline.weight(.medium))
            .frame(minHeight: 44)
            .disabled(importing || (!custom && !model.notificationsAllowed))
        }
    }

    private func importSound(_ source: URL) {
        stopPreview()
        failed = false
        importing = true
        Task {
            let temporary = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString + ".caf")
            defer {
                try? FileManager.default.removeItem(at: temporary)
                importing = false
            }
            do {
                try await Task.detached(priority: .userInitiated) {
                    try ImportedPrayerSound.prepare(source, at: temporary)
                }.value
                let imported = try ImportedPrayerSound.install(temporary, name: source.lastPathComponent)
                model.update { $0.prayerSound = imported }
                showing = false
            } catch {
                failed = true
            }
        }
    }

    private func playPreview() {
        guard let sound, sound.isAvailable, let preview = try? AVAudioPlayer(contentsOf: sound.url), preview.play() else {
            failed = true
            return
        }
        player = preview
        previewTask = Task {
            try? await Task.sleep(nanoseconds: UInt64(preview.duration * 1_000_000_000))
            if !Task.isCancelled { stopPreview() }
        }
    }

    private func stopPreview() {
        previewTask?.cancel()
        previewTask = nil
        player?.stop()
        player = nil
    }
}
