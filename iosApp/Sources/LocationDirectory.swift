import AlFalah
import Foundation
import zlib

struct DirectoryCity: Identifiable, Sendable {
    let id: String
    let country: String
    let name: String
    let region: String
    let latitude: Double
    let longitude: Double
    let zone: String

    func location(district: DirectoryDistrict?) -> PrayerLocation {
        PrayerLocation(
            name: name, latitude: district?.latitude ?? latitude,
            longitude: district?.longitude ?? longitude, zoneId: zone
        )
    }
}

struct DirectoryDistrict: Identifiable, Sendable {
    let id: String
    let cityID: String
    let name: String
    let latitude: Double
    let longitude: Double
}

struct LocationDirectory: Sendable {
    let citiesByCountry: [String: [DirectoryCity]]
    let citiesByID: [String: DirectoryCity]
    let districtsByCity: [String: [DirectoryDistrict]]
    private let districts: [DirectoryDistrict]

    private enum LoadError: Error { case missing, unreadable }

    private static let loading = Task.detached(priority: .utility) { try load() }

    static func catalog() async throws -> LocationDirectory {
        try await loading.value
    }

    private static func load() throws -> LocationDirectory {
        guard let url = Bundle.main.url(forResource: "prayer-locations", withExtension: "dat"),
              let file = gzopen(url.path, "rb") else { throw LoadError.missing }
        defer { gzclose(file) }

        var data = Data()
        var buffer = [UInt8](repeating: 0, count: 32_768)
        while true {
            let count = buffer.withUnsafeMutableBytes { gzread(file, $0.baseAddress, UInt32($0.count)) }
            guard count >= 0 else { throw LoadError.unreadable }
            if count == 0 { break }
            data.append(contentsOf: buffer.prefix(Int(count)))
        }

        var cities: [DirectoryCity] = []
        var districts: [DirectoryDistrict] = []
        for line in String(decoding: data, as: UTF8.self).split(separator: "\n") {
            let row = line.split(separator: "\t", omittingEmptySubsequences: false)
            guard row.count == 8, let latitude = Double(row[5]), let longitude = Double(row[6]) else { continue }
            switch row[0] {
            case "C":
                cities.append(DirectoryCity(
                    id: String(row[1]), country: String(row[2]), name: String(row[3]), region: String(row[4]),
                    latitude: latitude, longitude: longitude, zone: String(row[7])
                ))
            case "D":
                districts.append(DirectoryDistrict(
                    id: String(row[1]), cityID: String(row[2]), name: String(row[3]),
                    latitude: latitude, longitude: longitude
                ))
            default:
                continue
            }
        }
        guard !cities.isEmpty else { throw LoadError.unreadable }
        return LocationDirectory(
            citiesByCountry: Dictionary(grouping: cities, by: \.country),
            citiesByID: Dictionary(cities.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first }),
            districtsByCity: Dictionary(grouping: districts, by: \.cityID),
            districts: districts
        )
    }

    func nearest(latitude: Double, longitude: Double) -> (DirectoryCity?, DirectoryDistrict?) {
        func distance(_ lat: Double, _ lon: Double) -> Double {
            let delta = abs(lon - longitude)
            let east = min(delta, 360 - delta) * cos((lat + latitude) * .pi / 360)
            let north = lat - latitude
            return east * east + north * north
        }

        let city = citiesByID.values.min {
            distance($0.latitude, $0.longitude) < distance($1.latitude, $1.longitude)
        }
        if let district = districts.min(by: {
            distance($0.latitude, $0.longitude) < distance($1.latitude, $1.longitude)
        }) {
            let districtDistance = distance(district.latitude, district.longitude)
            if districtDistance < 0.35 * 0.35, let province = citiesByID[district.cityID],
               city.map({ $0.country == "TR" || districtDistance < distance($0.latitude, $0.longitude) }) ?? true {
                return (province, district)
            }
        }
        if let city, distance(city.latitude, city.longitude) < 0.65 * 0.65 { return (city, nil) }
        return (nil, nil)
    }
}

extension String {
    var placeSearchKey: String {
        folding(options: [.caseInsensitive, .diacriticInsensitive], locale: Locale(identifier: "en_US_POSIX"))
            .replacingOccurrences(of: "ı", with: "i")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
