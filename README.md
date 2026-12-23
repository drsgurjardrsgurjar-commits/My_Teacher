# My Teacher

Android-first teaching studio with a persistent lesson board, imported lesson pages, live teacher camera, recording, and an animated 3D teacher.

## Implemented in this first source commit

- Native Android app foundation using Kotlin and Jetpack Compose.
- Import multiple image files through Android's document picker.
- Keep imported pages in a lesson page strip and open a selected page on the board.
- Pan and zoom the selected board image.
- GitHub Actions workflow to build and upload a debug APK artifact.

## Not yet implemented

- PDF page rendering (PDF selection is not yet wired to a PDF renderer).
- Live camera preview and recording.
- 3D teacher runtime and GLB integration.
- The requested body animations and facial-expression mapping.

The 3D model asset is not yet committed. This repository must not be treated as a completed teacher app until these features are implemented and tested.

## Build

Run the **Android APK** workflow from the Actions tab. It builds a debug APK and uploads it as a workflow artifact.
