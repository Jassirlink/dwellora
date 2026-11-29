# Dwellora assets and dependency notices

Dwellora's brand mark, Canvas illustrations, UI and procedural room/furniture/roof geometry are authored in this project. No downloaded furniture models, stock photographs, external fonts or generated-image stand-ins are bundled. User-selected images remain user content.

The app includes an offline dependency inventory and bundled license/NOTICE texts at `app/src/main/assets/third_party_notices.txt`, accessible through **Settings → Third-party licences & notices**. `tools/generate_notices.py` regenerates it from the resolved Android lint dependency model, published POM metadata, embedded licenses and upstream supplements. A debug-model inventory includes development tooling as well as runtime dependencies. It is an inventory, not a legal certification.

| Component | Upstream notice |
| --- | --- |
| AndroidX / Compose / Room / WorkManager | [AndroidX license](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) |
| Kotlin, Coroutines, Serialization | [JetBrains Kotlin](https://github.com/JetBrains/kotlin) |
| Dagger / Hilt | [Dagger](https://github.com/google/dagger) |
| SceneView | [SceneView](https://github.com/sceneview/sceneview) |
| Filament and bundled rendering resources | [Filament](https://github.com/google/filament) |
| ARCore SDK / Google Play Services for AR | [ARCore Additional Terms](https://developers.google.com/ar/develop/terms), [Google Terms](https://policies.google.com/terms), [Google Privacy Policy](https://policies.google.com/privacy) |
| JSR-305 reference annotations | [Upstream BSD notice](https://chromium.googlesource.com/external/jsr-305/+/fdfdc61084f5084c0ea2fd344c3840c4bda3e893/ri/LICENSE), retained in the offline notices |

Keep attribution and vendor terms with distributed artifacts, including notices for future native/assets dependencies. This task does not choose a distribution license for the owner's original Dwellora source code.
