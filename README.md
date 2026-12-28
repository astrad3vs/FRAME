# FRAME. 0.3 · Android preview

This separate test build installs as FRAME 0.3 for Android 10 and newer. Keep 0.2 for side-by-side comparisons. The app requests camera permission only. Its model, editing and saved looks stay on the device. The source contains no private signing key, user photos or credentials.

## Try the wardrobe again

1. Start with the same light, phone position and mirrored wardrobe as before. Choose Director. Try it once with auto zoom switched off.
2. Watch where the green brackets land. The app can withhold a suggestion. Tap the wardrobe handle or another textured area to override. A blank panel is hard to track. Tap the zoom value to start again.
3. Repeat with a curtain over the reflected window and then with a white shirt or pale object in front of it. Record misses and false positives. Compare the original JPEGs under the same conditions. Avoid sharing identifiable reflections.
4. Choose Photo to switch off suggestions. Flip switches cameras. Pinch zoom and the shutter remain manual options. Auto zoom is a restrained digital crop.

## Edit

Tap Auto after capture. Open Manual to refine its values. Swipe sideways through the category and slider names. Double-tap the displayed value to reset one adjustment. Hold the photo to see the original. Use Undo and Redo to revisit edits. Open Looks and pick an empty slot to name and save all adjustments. You can reuse or replace three looks.

| Group | Adjustments |
| --- | --- |
| Light | Exposure, contrast, highlights, shadows, whites, blacks |
| Colour | Warmth, tint, vibrance, saturation |
| Curve | Low, middle and high points of a piecewise tone curve |
| Mixer | Hue, saturation and luminance in eight colour ranges |
| Grading | Separate shadow and highlight hues and amounts, plus balance. Raise a tone amount to see the hue. |
| Detail | Sharpening, texture, vignette and grain |

Save original keeps the captured JPEG. Save edit creates a separate JPEG in Pictures/FRAME. Wait for the save confirmation. Unsaved work is discarded when leaving review. Preview is downsampled. Export reopens the capture and processes strips, up to 13 MP or a lower memory-dependent limit. Pixel-scale texture and grain may look different at full resolution. This is an sRGB JPEG editor. It cannot restore clipped detail or change real sensor exposure after capture.

## What changed

- Subjects.kt runs TensorFlow EfficientDet-Lite0 locally using Google LiteRT. The int8 model takes 320 × 320 RGB with uint8 input and returns boxes, class IDs and scores. Detection is used during search and on the captured image. A model failure leaves the basic guide available.
- Director.kt prioritises taps, faces, recognised objects and finally distinctive regions. It rejects likely glare before automatic selection. The classifier uses brightness, clipping, neutral colours and local variation. It does not understand mirrors or recognise every object. Wardrobe and tree are outside this detector's named classes. Reflected people can still be detected. Highlights may cause pale objects to be missed.
- Develop.kt measures the captured image histogram, near-neutral colours and saturation. It compares the median in a central patch around the highest-ranked detection with the full frame when an object is found. It uses bounded rules for the grade. It does not generate pixels using an online model or learn your taste. All values are editable.
- Lens.kt uses Android Camera2. Main.kt contains the UI, lifecycle and saving logic. Graphics.kt draws the guide and tutorial.

## Training and checks

Run python training/train.py from this folder with NumPy installed to reproduce the separate glare classifier weights. This trains only the logistic glare filter. The object detector is pretrained. With seed 7251 and 8,000 synthetic training patches, the model alone flagged 940/1,000 simulated glare patches and falsely flagged 83/1,000 other simulated patches on a separate generated holdout. These are simulation results, not field accuracy. Further conservative thresholds also run in the app.

With a JDK and Kotlin CLI installed run bash checks/run.sh. The 82 JVM checks cover tracking, rejection, deliberate override, three simulated cabinet/window cases, grading, individual adjustments and strip boundaries. They do not exercise camera drivers. Recheck exposure, crop, memory, focus, save and grade quality on real devices.

## Build and GitHub

Open the folder containing settings.gradle in Android Studio. Use JDK 17, Android SDK 35 and an internet connection for initial dependency resolution. Build with gradlew.bat assembleDebug on Windows or ./gradlew assembleDebug on macOS or Linux. Output goes to app/build/outputs/apk/debug. The distributed APK was assembled with Android SDK tools and the Kotlin compiler directly. The Gradle and GitHub Actions builds have not been exercised here. Signing keys differ between environments.

Clone this private repository with an authorised GitHub account.

    git clone https://github.com/astrad3vs/FRAME.git
    cd FRAME

The Android preview workflow runs only when manually dispatched in Actions.

## Third-party assets

The model and labels come from TensorFlow EfficientDet-Lite0 detection metadata v1. See app/src/main/assets/Models.txt and LiteRT-LICENSE.txt. Model SHA-256 is 2e04c53bfeac0ac2a30c057c7e2a777594ce39baaac35a92f74fb1e8c4fc4e0b. No licence is granted here for public distribution of the original FRAME source.
