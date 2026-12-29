import AlFalah
import SwiftUI
import UIKit

struct FalahLocationChoices: View {
    private enum Selection: String, Identifiable {
        case country, city, district
        var id: Self { self }
    }

    @ObservedObject var model: FalahModel
    let onLocationChosen: () -> Void
    @Environment(\.openURL) private var openURL
    @Environment(\.falahColors) private var colors
    @State private var catalog: LocationDirectory?
    @State private var failedToLoad = false
    @State private var country: String?
    @State private var cityID: String?
    @State private var districtID: String?
    @State private var selection: Selection?

    private var text: AppText { model.text }
    private var locale: Locale { Locale(identifier: text.language) }
    private var city: DirectoryCity? { cityID.flatMap { catalog?.citiesByID[$0] } }
    private var districts: [DirectoryDistrict] { cityID.flatMap { catalog?.districtsByCity[$0] } ?? [] }
    private var district: DirectoryDistrict? { districts.first { $0.id == districtID } }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    locationSummary
                    Text(text.get(key: "location"))
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.accent)
                        .accessibilityAddTraits(.isHeader)
                        .padding(.leading, 16)
                    Toggle(text.get(key: "currentLocation"), isOn: Binding(
                        get: { model.preferences.useDeviceLocation },
                        set: { enabled in
                            if !enabled { restoreSelection() }
                            model.setUseDeviceLocation(enabled)
                        }
                    ))
                    .font(.subheadline.weight(.medium))
                    .padding(15)
                    .background(colors.card, in: RoundedRectangle(cornerRadius: 8))

                    if model.preferences.useDeviceLocation {
                        deviceLocationStatus
                    } else {
                        manualSelection
                    }
                }
                .frame(maxWidth: 680)
                .padding(16)
                .frame(maxWidth: .infinity)
            }
            if !model.preferences.useDeviceLocation {
                Button {
                    guard let city else { return }
                    model.chooseCity(city, district: district)
                    onLocationChosen()
                } label: {
                    Text(text.get(key: "save")).frame(maxWidth: .infinity)
                }
                .buttonStyle(FalahPillStyle())
                .disabled(city == nil)
                .frame(maxWidth: 680)
                .padding(.horizontal, 16)
                .padding(.vertical, 4)
                .frame(maxWidth: .infinity)
                .background(colors.surfaceContainer)
            }
        }
        .allowsHitTesting(selection == nil)
        .accessibilityHidden(selection != nil)
        .overlay {
            if let selection {
                LocationOptionDialog(
                    title: text.get(key: selection.rawValue), text: text, options: options(for: selection),
                    selected: selectedID(for: selection), allowsClearing: selection == .district,
                    close: { self.selection = nil }
                ) { id in
                    switch selection {
                    case .country:
                        if country != id {
                            country = id
                            cityID = nil
                            districtID = nil
                        }
                    case .city:
                        if cityID != id {
                            cityID = id
                            districtID = nil
                        }
                    case .district:
                        districtID = id
                    }
                    self.selection = nil
                }
            }
        }
        .task {
            restoreSelection()
            do {
                catalog = try await LocationDirectory.catalog()
                if cityID == nil, let old = model.preferences.location, old.name != "", old.name != "coordinates" {
                    let nearest = catalog?.nearest(latitude: old.latitude, longitude: old.longitude).0
                    if let nearest, nearest.name.placeSearchKey == old.name.placeSearchKey {
                        country = nearest.country
                        cityID = nearest.id
                    }
                }
            } catch {
                failedToLoad = true
            }
        }
        .alert(text.get(key: "locationPermission"), isPresented: $model.openLocationSettings) {
            Button(text.get(key: "systemSettings")) {
                if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
            }
            Button(text.get(key: "close"), role: .cancel) {}
        }
    }

    private var locationSummary: some View {
        let code = model.preferences.useDeviceLocation ? model.preferences.country : country
        return VStack(spacing: 5) {
            Text(selectedPlace ?? text.get(key: model.gettingLocation ? "locating" : "chooseLocation"))
                .font(.title2)
            if let code {
                Text(countryName(code)).font(.subheadline)
            }
        }
        .multilineTextAlignment(.center)
        .padding(20)
        .frame(maxWidth: .infinity, minHeight: 128)
        .foregroundStyle(colors.onSelection)
        .background(colors.selection, in: RoundedRectangle(cornerRadius: 16))
    }

    private var selectedPlace: String? {
        if let city, !model.preferences.useDeviceLocation {
            return [city.name, district?.name].compactMap { $0 }.joined(separator: " / ")
        }
        let saved = model.preferences
        let showSaved = saved.useDeviceLocation || (country == saved.country && cityID == saved.cityID)
        guard showSaved, let name = saved.location?.name, !name.isEmpty, name != "coordinates" else { return nil }
        return model.locationTitle
    }

    private var deviceLocationStatus: some View {
        VStack(alignment: .leading, spacing: 4) {
            if model.gettingLocation { Text(text.get(key: "locating")) }
            if let message = model.locationMessage { Text(text.get(key: message)).foregroundStyle(.red) }
            if !model.gettingLocation && (model.preferences.location == nil || model.locationMessage != nil) {
                Button(text.get(key: "retryLocation"), action: model.requestLocation)
                    .frame(minHeight: 44)
            }
        }
        .font(.caption)
        .padding(.horizontal, 15)
    }

    private var manualSelection: some View {
        Group {
            selector(.country, value: country.map(countryName), enabled: catalog != nil)
            selector(.city, value: city?.name, enabled: country != nil && catalog != nil)
            if country == "TR" || !districts.isEmpty {
                selector(.district, value: city == nil ? nil : district?.name ?? text.get(key: "noDistrict"),
                         enabled: !districts.isEmpty)
            }
            if failedToLoad {
                Text(text.get(key: "locationFailure")).foregroundStyle(.secondary)
                ForEach(PrayerCalendarKt.prayerCities(), id: \.name) { location in
                    Button {
                        model.saveManualLocation(location)
                        onLocationChosen()
                    } label: {
                        FalahSettingsLabel(title: location.name)
                    }
                    .buttonStyle(.plain)
                }
            } else if catalog == nil {
                ProgressView().frame(maxWidth: .infinity)
            }
        }
    }

    private func selector(_ item: Selection, value: String?, enabled: Bool) -> some View {
        Button {
            selection = item
        } label: {
            FalahSettingsLabel(title: text.get(key: item.rawValue), subtitle: value, trailing: true)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.55)
    }

    private func restoreSelection() {
        country = model.preferences.country
        cityID = model.preferences.cityID
        districtID = model.preferences.districtID
    }

    private func countryName(_ code: String) -> String {
        locale.localizedString(forRegionCode: code) ?? code
    }

    private func options(for item: Selection) -> [LocationOption] {
        let items: [LocationOption]
        switch item {
        case .country:
            items = catalog?.citiesByCountry.keys.map { LocationOption(id: $0, title: countryName($0)) } ?? []
        case .city:
            let cities = country.flatMap { catalog?.citiesByCountry[$0] } ?? []
            let counts = Dictionary(grouping: cities, by: \.name)
            items = cities.map {
                let showRegion = (counts[$0.name]?.count ?? 0) > 1 && !$0.region.isEmpty
                return LocationOption(id: $0.id, title: showRegion ? "\($0.name) · \($0.region)" : $0.name)
            }
        case .district:
            items = districts.map { LocationOption(id: $0.id, title: $0.name) }
        }
        return items.sorted {
            $0.title.compare($1.title, options: [.caseInsensitive, .diacriticInsensitive], locale: locale) == .orderedAscending
        }
    }

    private func selectedID(for item: Selection) -> String? {
        switch item {
        case .country: country
        case .city: cityID
        case .district: districtID
        }
    }
}

private struct LocationOption: Identifiable {
    let id: String
    let title: String
    let searchKey: String

    init(id: String, title: String) {
        self.id = id
        self.title = title
        searchKey = (title + " " + id).placeSearchKey
    }
}

private struct LocationOptionDialog: View {
    let title: String
    let text: AppText
    let options: [LocationOption]
    let selected: String?
    let allowsClearing: Bool
    let close: () -> Void
    let choose: (String?) -> Void
    @State private var query = ""

    var body: some View {
        let key = query.placeSearchKey
        let visible = key.isEmpty ? options : options.filter { $0.searchKey.contains(key) }
        FalahChoiceDialog(title: title, closeLabel: text.get(key: "close"), close: close) {
            FalahSearchField(query: $query, placeholder: title, clearLabel: text.get(key: "clearSearch"))
            ScrollView {
                LazyVStack(spacing: 0) {
                    if allowsClearing {
                        FalahSettingsChoice(text.get(key: "noDistrict"), selected: selected == nil) { choose(nil) }
                    }
                    ForEach(visible) { option in
                        FalahSettingsChoice(option.title, selected: selected == option.id) { choose(option.id) }
                    }
                    if visible.isEmpty { Text(text.get(key: "noLocationMatch")).foregroundStyle(.secondary) }
                }
            }
            .frame(maxHeight: min(CGFloat(visible.count + (allowsClearing ? 1 : 0)) * 48 + 36, 286))
            .scrollDismissesKeyboard(.interactively)
        }
    }
}
