Group Project for the Designmaxxers group for the AI 350 class 2026 fall semester

Group members:
Isaac Harding
Noah Sutherland
Owen Kromrey
Parker Seehafer

## Maps setup (each teammate does this once)

The outdoor map is Google Maps, and it needs an API key. The key stays on your own computer and is never committed.

1. In the [Google Cloud console](https://console.cloud.google.com/), create a project (or reuse one) and enable **Maps SDK for Android**.
   Google requires billing on the project, but plain map loads in an Android app are $0.
2. Go to **APIs & Services > Credentials > Create credentials > API key**.
   Optional: restrict the key to Android apps with package `com.example.classmaps` and your debug SHA-1. To find the SHA-1, run `./gradlew signingReport`.
3. Open `local.properties` in the project root and add this line:
   ```
   MAPS_API_KEY=your-key-here
   ```
4. Sync Gradle and run the app. On the emulator, use a system image that includes **Google Play** or **Google APIs**.

If the key is missing, the map shows up as a blank grey grid and the app displays a toast.

## Indoor maps

- The floor plans come from the campus Emergency Safety Map PDFs. They're stored as `res/drawable-nodpi/floor_<building>_<floor>.webp`.
- `CampusBuildings.java` lists each building with its map coordinates and floors.
- Open a building's floor plans with `BuildingMapActivity.createIntent(context, "Schneider Hall", "303")`. The room number is optional; when it's given, the screen opens on that room's floor.
- Hibbard's PDF only covers floors 5–7 and the penthouse.
