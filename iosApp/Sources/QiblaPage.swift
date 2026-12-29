import AlFalah
import CoreGraphics
import CoreLocation
import SwiftUI

@MainActor
private final class CompassModel: NSObject, ObservableObject, @preconcurrency CLLocationManagerDelegate {
    @Published var heading: Double?
    private let manager = CLLocationManager()

    override init() {
        super.init()
        manager.delegate = self
        manager.headingFilter = 1
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
        manager.distanceFilter = 1000
    }

    func start() {
        guard CLLocationManager.headingAvailable() else { return }
        manager.startUpdatingHeading()
        if manager.authorizationStatus == .authorizedWhenInUse || manager.authorizationStatus == .authorizedAlways {
            manager.startUpdatingLocation()
        }
    }

    func stop() {
        manager.stopUpdatingHeading()
        manager.stopUpdatingLocation()
        heading = nil
    }

    func locationManager(_ manager: CLLocationManager, didUpdateHeading value: CLHeading) {
        guard value.headingAccuracy >= 0, value.headingAccuracy < 35, value.trueHeading >= 0 else {
            heading = nil
            return
        }
        heading = value.trueHeading
    }

    func locationManagerShouldDisplayHeadingCalibration(_ manager: CLLocationManager) -> Bool { true }
}

struct QiblaPage: View {
    @Environment(\.falahColors) private var colors
    let calendar: PrayerCalendar
    let text: AppText
    let locationTitle: String
    let chooseLocation: () -> Void
    @StateObject private var compass = CompassModel()
    @Environment(\.scenePhase) private var scene
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let bearing = calendar.qibla()
        let relative = PrayerCalendarKt.headingDifference(bearing: bearing, heading: compass.heading ?? 0)
        let aligned = compass.heading != nil && abs(relative) <= 5
        GeometryReader { viewport in
            let size = min(350, max(0, viewport.size.width - 40))
            ScrollView {
                CenteredCompassLayout(minimumHeight: max(0, viewport.size.height - 32)) {
                    VStack(spacing: 6) {
                        Button(action: chooseLocation) {
                            HStack(spacing: 6) {
                                FalahIcon(name: "Location", size: 18)
                                Text(locationTitle)
                            }
                            .font(.subheadline.weight(.medium))
                            .frame(minHeight: 44)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.borderless)
                        FalahIcon(name: "Kaaba", size: 32).foregroundStyle(colors.accent)
                    }
                    face(relative: relative, heading: compass.heading ?? 0)
                        .frame(width: size, height: size)
                        .accessibilityHidden(true)
                    VStack(spacing: 6) {
                        Text("\(Int(bearing.rounded()) % 360)°")
                            .font(.largeTitle.weight(.semibold))
                            .monospacedDigit()
                        Text(text.get(key: "trueNorth")).font(.subheadline.weight(.semibold))
                        Text(text.get(key: aligned ? "aligned" : compass.heading == nil ? "compassUnavailable" : "compassGuide"))
                            .foregroundStyle(aligned ? colors.accent : Color.secondary)
                        FalahIcon(name: "QiblaAligned")
                            .foregroundStyle(colors.accent)
                            .frame(height: 32)
                            .opacity(aligned ? 1 : 0)
                            .scaleEffect(aligned || reduceMotion ? 1 : 0.55)
                            .animation(reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.65), value: aligned)
                            .accessibilityHidden(true)
                    }
                    .multilineTextAlignment(.center)
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 16)
            }
        }
        .onAppear { compass.start() }
        .onDisappear { compass.stop() }
        .onChange(of: scene) { phase in
            if phase == .active { compass.start() } else { compass.stop() }
        }
    }

    private func face(relative: Double, heading: Double) -> some View {
        Canvas { context, size in
            let radius = min(size.width, size.height) * 0.47
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            let border = Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2))
            context.fill(border, with: .color(colors.surfaceContainer))
            context.stroke(border, with: .color(.secondary.opacity(0.4)), lineWidth: 1)
            func point(_ angle: Double, _ distance: CGFloat) -> CGPoint {
                let radians = CGFloat(angle) * .pi / 180
                return CGPoint(x: center.x + CoreGraphics.sin(radians) * distance,
                               y: center.y - CoreGraphics.cos(radians) * distance)
            }
            for tick in 0..<72 {
                let angle = Double(tick * 5) - heading
                let quarter = tick.isMultiple(of: 18)
                var line = Path()
                line.move(to: point(angle, radius * (quarter ? 0.84 : 0.91)))
                line.addLine(to: point(angle, radius * 0.97))
                context.stroke(line, with: .color(quarter ? colors.accent : .secondary), lineWidth: quarter ? 2 : 1)
            }
            for (index, key) in ["north", "east", "south", "west"].enumerated() {
                let label = Text(text.get(key: key)).font(.headline)
                context.draw(label, at: point(Double(index * 90) - heading, radius * 0.71))
            }
            let radians = CGFloat(relative) * .pi / 180
            let sine = CoreGraphics.sin(radians)
            let cosine = CoreGraphics.cos(radians)
            func rotated(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
                CGPoint(x: center.x + x * cosine - y * sine,
                        y: center.y + x * sine + y * cosine)
            }
            var pointer = Path()
            pointer.move(to: rotated(0, -radius * 0.61))
            pointer.addLine(to: rotated(radius * 0.16, radius * 0.35))
            pointer.addLine(to: rotated(0, radius * 0.14))
            pointer.addLine(to: rotated(-radius * 0.16, radius * 0.35))
            pointer.closeSubpath()
            context.fill(pointer, with: .color(colors.accent))
        }
    }
}

private struct CenteredCompassLayout: Layout {
    let minimumHeight: CGFloat
    private let gap: CGFloat = 10

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let sizes = subviews.map { $0.sizeThatFits(proposal) }
        let height = sizes[1].height + 2 * (max(sizes[0].height, sizes[2].height) + gap)
        return CGSize(width: proposal.width ?? sizes[1].width, height: max(minimumHeight, height))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let contentProposal = ProposedViewSize(width: bounds.width, height: nil)
        let halfCompass = subviews[1].sizeThatFits(contentProposal).height / 2
        subviews[0].place(at: CGPoint(x: bounds.midX, y: bounds.midY - halfCompass - gap),
                          anchor: .bottom, proposal: contentProposal)
        subviews[1].place(at: CGPoint(x: bounds.midX, y: bounds.midY),
                          anchor: .center, proposal: contentProposal)
        subviews[2].place(at: CGPoint(x: bounds.midX, y: bounds.midY + halfCompass + gap),
                          anchor: .top, proposal: contentProposal)
    }
}
