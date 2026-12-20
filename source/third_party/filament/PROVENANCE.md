# Google Filament — vendored native libraries (0.4.0)

The 3D spatial scene renders with Google Filament (Apache-2.0), Google's physically
based rendering engine. Only the arm64-v8a JNI libraries and the Java API classes
are vendored; the full AARs are NOT redistributed here (recorded below by SHA-256).

| Artifact | Source | SHA-256 |
|---|---|---|
| filament-android-1.51.0.aar | https://repo1.maven.org/maven2/com/google/android/filament/filament-android/1.51.0/filament-android-1.51.0.aar | 7d119ed086b9e179ad58dac236f94f72e86e776c1549300f8bb5df87495ed802 |
| gltfio-android-1.51.0.aar | https://repo1.maven.org/maven2/com/google/android/filament/gltfio-android/1.51.0/gltfio-android-1.51.0.aar | 912facb56850675257fc31987cc863c4b5cd9bfbb7594e34716c98b9ac7e9e54 |
| jni/arm64-v8a/libfilament-jni.so | extracted from filament-android-1.51.0.aar | 314a0b43397e8b250a7545765c9c36cca91f5af058ba78711e37c43758d09f43 |
| jni/arm64-v8a/libgltfio-jni.so | extracted from gltfio-android-1.51.0.aar | 403201a6d7a73b19c2d42b26eaa8e85245994dc8996db755ed6a503cfad2970c |

License: Apache-2.0 (https://github.com/google/filament/blob/main/LICENSE).
Copyright Google LLC. gltfio's ubershader materials are compiled into the native
library; the scene geometry itself is generated procedurally at build time by
tools/make_room_glb.py into app/src/main/assets/room.glb (no external model files).
If Filament cannot initialize on a device, RoomView keeps the canvas scene —
rendering degrades, never disappears.
