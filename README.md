# FRAME v0.24 · Android preview

**[Download FRAME 0.24 for Android](https://github.com/astrad3vs/FRAME/releases/download/v0.24/FRAME-0.24.apk)** · Signed APK · Android 10+

## Build 26 · Camera controls

- The viewfinder stays in place when switching quick controls. Compact layouts keep Presets in the toolbar. Photo, Director, Scout and all nine More modes remain available.
- Tap a zoom ratio to select it. Tap the selected gold ratio or 1× to reset. Hold any ratio to open the zoom dial or Scout crop choices. At intermediate zoom levels the gold reset key shows the current value.
- Neutral surfaces, a simpler shutter, and a single sheet entrance replace the moving background and staggered tiles. Crop and automatic framing transitions take 260 ms at default animation speed. Opening a photo no longer scales or sweeps light across it.
- Camera capture, offline models and export processing are unchanged in this release.

## Build 25 · Follow the shot

- In Scout, let the gold box follow the subject as you approach. Drag the box to pin it or pull the bottom-right dot to resize it. Tap inside to preview the crop. The shutter keeps the full camera frame unless you deliberately pin, resize, select a crop size or expand the suggestion. Rescan starts fresh. Save full original retains the original camera JPEG, including any camera zoom.
- Director and Scout now check a patch at multiple sizes. Director continues checking after alignment. A brief miss holds the last Scout box. A sustained loss clears it so a stale crop cannot be applied. Plain surfaces, large jumps, occlusion and changes in viewpoint can still break tracking.
- Preview and export now budget pixels for the selected region. The editor requests up to 2.6 MP depending on memory. At 3× and higher, FRAME requests reduced edge enhancement if available. New defaults are JPEG 100 for capture and 98 for edited copies. Explicit capture preferences remain in effect. Digital zoom cannot recover detail beyond the captured signal.

## Build 24 · Vision and photo critique

- **Returning users** can verify once and stay signed in locally. Existing device sign-ins need one last successful Android check to migrate. Select **Require screen lock each launch** to keep the old behaviour. Settings also has Launch lock and Sign out. Guests remain guests. No online account is involved.
- **Vision** appears in quick controls for stills outside Scout. Select a photo and use the adjustable overlay as a framing guide. It is centre-cropped to fit and never baked into a shot. The reference is kept in memory until cleared, sign-out or activity destruction. Tap Auto twice and choose **Match reference** for approximate brightness, contrast, warmth and vibrance matching with a strength control. It cannot infer an exact lens or scene geometry.
- **Zebra** shows approximate near-white and near-black areas of the camera preview. Red and blue stripes stay out of saved photos.
- **Critique** is optional. It examines the original, shows a clipping map when useful and combines exposure measurements, object position and a learned technical quality check. Choose Apply Auto for an editable grade or Retake with Director for the first suggested action. Follow the draft or discard confirmation if prompted.
- Scout considers whether a proposed crop would cut into a confidently detected subject. It can recommend the full shot instead. Personal Auto now separates portrait examples from other scenes.
- Updated the in-app mark, camera controls, editor, masks, crop, gallery, settings and animated sheets. Reduced-motion settings are respected by the new transitions.

### Technical quality model

Run `python training/quality.py /path/to/imagenette2-160` with Pillow, NumPy and scikit-learn to fit the four-way logistic classifier and regenerate QualityWeights.kt. The script uses [Imagenette](https://github.com/fastai/imagenette) with a fixed seed, 2,500 training originals and 600 separate validation originals. Each yields an unaltered thumbnail and three synthetic variants with blur, noise or reduced contrast. The raw classifier correctly labelled 2,310 of 2,400 validation thumbnails. Rows below are true transformations and columns are predictions.

| Transformation | Original | Blur | Noise | Haze |
|---|---:|---:|---:|---:|
| Original | 546 | 7 | 3 | 44 |
| Blur | 3 | 592 | 0 | 5 |
| Noise | 0 | 0 | 600 | 0 |
| Haze | 24 | 4 | 0 | 572 |

This measures synthetic degradation recognition, not artistic judgement or real phone accuracy. Android applies a confidence threshold and suppresses extreme or flat inputs. Resizing, subject motion, fog, bokeh and deliberate grain may change results. Auto adjusts candidate contrast or detail conservatively. It cannot restore missing focus or clipped information. No user photos were used for this training.

## Build 23 · Camera controls and film

- The mode strip sits below the viewfinder. Tap the focus hint in Photo or use the controls icon to swap the strip for quick controls. Tap the hint again, Done, the controls icon, Back or the viewfinder to restore the strip. Director and Scout keep their own guidance actions.
- Hold the viewfinder in Photo or a styled still mode to see the feed without the colour preview. Release to restore the preview. This does not reset your film choice, change hardware exposure or remove composition guides.
- Two new original looks join the film picker. Ember gives bright edges a subtle warm glow and cooler shadows. Dune gives daylight photos softer contrast and muted greens. Both vary grain with brightness. The preview approximates colour. The editor and exported edit render the full effect.
- The editor uses one dark tool surface, gold selection markers and a graduated slider. Film thumbnails have a selection border and a second tap reveals strength.

## Build 22 · Auto colour

Tap **Auto** to grade a photo. Tap again to preview **Natural** or **Film print**, drag Strength, and choose Done or Cancel. Auto replaces global adjustments and keeps the current film, crop, spots and masks. Use Undo to return to the previous grade.

FRAME estimates exposure in linear light, measures near-neutral colours across three tonal ranges and checks the rendered result for clipped channels. Film print adds an editable tone curve and restrained colour separation. A grey ramp estimates how much cast the selected film introduces. The strength slider scales the Auto correction independently of film intensity.

This is an original offline implementation inspired by [FilmForge](https://github.com/sobbify/filmforge). It uses FRAME’s existing on-device ranking and processing. It does not reproduce FilmForge’s stocks, crystal simulation or halation. Woodland remains available for forest scenes.

## Build 21 · Live mode previews and capture controls

Open **More** for nine illustrated mode cards. Tap the active mode to change it. Photo clears mode settings. The gold dial is the still shutter. Video uses a red circle to record and a square to stop.

- **Master** displays a live RGB histogram, opens available manual controls and requests JPEG quality 100. The editor export quality is separate.
- **Portrait** warms and softens detail. **Landscape** boosts texture and vibrance with distant focus where available. **Street** adds grain and muted colours. **Night** lifts shadows and cools bright lights. **Macro** starts near and sharpens detail. Tap to return to autofocus. These use editable grades, not synthetic depth effects or multi-frame night capture.
- The viewfinder approximates colour and contrast alongside film. Texture, grain, local changes and full tonal processing appear in the editor. Save the edit for the look. Save full original bypasses grading.
- **SCENE** means a hardware scene is requested. **LOOK** indicates processing with standard camera controls. **MF** means manual focus. On lenses without matching scenes the app requests exposure compensation when available.
- **Light trails** requests a slow exposure. If the set shutter time is under 100 ms, **STACK** combines three seconds of preview frames using the brightest values. Use a tripod. The stack is limited to preview resolution (up to 900 × 1200) and becomes the source image.
- **Video** targets 30 fps at 8 or 16 Mbps. **Cinema** requests 24 fps at 24 Mbps. Both use the camera's available video sizes and rates. The readout shows requested settings, not measured encoding throughput.

## Build 20 · Capture modes and steadier zoom

Tap **More** in the camera strip. The active mode replaces More. Tap its name to choose another mode or Photo to return.

- **Master** opens the live manual controls. **Light trails** requests ISO 50 and 0.4 seconds within sensor limits. It disables stabilization for intentional motion. Use Pro to change the exposure.
- **Portrait**, **Landscape**, **Street** and **Night** use supported camera scenes plus editable colour adjustments. **Macro** biases adjustable focus toward close subjects. These modes do not add a physical lens or synthesize depth blur.
- **Video** and **Cinema** record H.264 MP4 to Movies/FRAME. Cinema requests 24 fps when exposed by the camera. Tap Muted to opt into microphone audio before recording. Still presets and masks do not apply to video. Stop recording before changing modes.
- Hold the white zoom reading outside Scout for a logarithmic dial. Millimetres are approximate full-frame equivalents. At high zoom the inset shows a frozen reference captured before zooming when available. Tap it to hide it.
- Supported cameras request optical stabilization or electronic video stabilization. Rear stills additionally use a gyro-driven crop above 1.5× when available. The preview correction and edited image share the same window. Up to 14% of each dimension is reserved, with a corresponding reduction in requested sensor zoom. Original JPEG exports preserve the wider camera image. Scout and light trails skip the gyro crop. Physical devices vary.

## Build 19 · Live Pro controls, Scout fixes and glass styling

Open the sliders icon above the viewfinder and tap **Pro**. Scroll the control strip sideways. Pick a setting, move the slider and watch the live preview. Tap Done to keep the changes for that camera session. Auto restores exposure, focus and white balance. Switching cameras or reopening the camera resets sensor controls.

- ISO and shutter work together. Adjusting either starts manual exposure with the companion value taken from the latest meter reading when available. EV switches back to automatic exposure.
- Focus runs from Auto through near to infinity. WB lists camera presets. Approximate Kelvin uses manual channel gains and a camera colour matrix on supported hardware. It is not a calibrated temperature measurement.
- Quality selects 90–100% capture JPEG quality, saved on this phone. FRAME requests the largest regular JPEG size matching the preview aspect ratio. The edited export has its own quality and memory limits. Maximum quality may increase file size and capture time.
- Scout checks for a changed scene before displaying a result. Rescan preserves camera zoom. An outside tap leaves a chosen frame alone and cancelling a drag restores its position.
- Translucent panels, animated light gradients and glass highlights are preview and navigation effects only.

## Build 18 · Viewfinder and camera zoom

Tap a mode across the top of the photo or swipe between Photo, Director and Scout. The left grid icon opens composition guides. The illustrated circle opens Film. Use the timer for quick controls and the white shutter to take a photo.

**Camera zoom** uses the range exposed by the selected front or rear Camera2 device. Android 11 and later use the zoom ratio range when available. Android 10 and cameras without that range use the reported digital crop limit. Pinch for intermediate values or tap a shortcut for the exact wide or maximum setting. Tap the white reading to reset. Some phones reserve extra lenses or higher zoom for the manufacturer's camera. Digital zoom can reduce detail.

**Scout** shows an animated rim during the scan. Drag the bright window to position it. Tap it or the hint to expand it, then tap the photo to return. Hold the white zoom reading to choose a separate digital crop. The reading always indicates camera zoom. The crop is applied on top of it. Moving to another zoom rescans the scene.

The frame, lettering and controls are preview overlays. They stay out of the saved JPEG.

## Build 17 · Independent mask editing and multipoint curves

Tap **Masks → + Mask**. Choose Radial, Linear, Brush or Object. In Object, tap the subject and adjust Tolerance for nearby connected colours. This offline selection uses a 160 × 160 sample. It can miss thin edges or include a similar background. Brush layers let you paint or erase. Shape controls change the region or opacity.

Select a layer and choose Light, Colour, Curve, Mixer, Grade or Detail. Each layer starts neutral. Edits are calculated from the globally adjusted image and blended inside the selection. Overlapping layers add their changes and may clip. Use Hide to check the effect and More to rename, duplicate, reset or delete a layer. Undo works within the mask session. **Photo** and **Apply** commit the stack together. Cancel discards the session. Autosave covers committed edits. Cropping remaps selections and repair centres. Copy and presets exclude local layers.

**Colour → Overall saturation** adjusts every hue in the current scope. **Mixer** controls a specific hue range. Tap Pick and sample the photo or choose a band manually. The setting names include the band, such as Orange saturation. Grade uses distinct shadow, midtone and highlight intensity controls.

**Curve** supports up to 32 points on each of RGB, Red, Green and Blue. Tap open space to add a point. Drag to change input and output, or select a point and tap Delete. Endpoints keep their horizontal positions. The graph shows the original image histogram. Channel Reset leaves the other curves alone. Curves persist in drafts, copied adjustments and presets.

The timer icon opens camera shortcuts. Export shows output dimensions, quality and destination. Legacy looks are available in Presets. Android hardware support varies. The app remains offline.

## Build 16 · Local masks, Scout and library

- The camera offers a light toggle on supported devices and a wide zoom shortcut on Android 11+ cameras exposing zoom below 1×.
- **Scout** lights the preview while it checks compositions. Drag the suggested frame, tap inside to zoom into it, then shoot. Tap again to return or use Rescan. The zoom previews the same digital crop used for saving. The shutter flash and diagonal reveal are screen effects.
- **Masks** in the editor opens local adjustments. Use **+ Mask** to layer Radial, Linear or Brush selections. Move gradients with one finger, pinch and twist with two, or scroll the controls for precise sizing. Overlay shows the selection in red. Exposure, warmth and colour affect only the selection. Invert swaps the selected area. Apply commits the stack to edit history and the current draft. Cancel discards pending changes.
- Masks are image-specific. Copying a look skips them. Build 17 remaps them after a crop. Each brush layer holds 3,000 interpolated samples. Brush size affects subsequent strokes.
- **Gallery** beside the shutter shows accessible exports from Pictures/FRAME. Tap a thumbnail, swipe, open the grid, mark a local favourite, share or edit. Import opens Android’s file picker.
- The welcome screen has original sunrise artwork, device sign-in and guest access. This build uses the existing offline models. No online account is required.

## Build 15 · Woodland Auto
For shaded foliage framing a brighter path, Auto can now use a small on-device colour regression model. It uses a 12 × 16 brightness map, a soft foreground gradient and foliage colour to blend tone curves. Tap Woodland in Adjust to change strength or return to natural Auto. Also available manually from Presets.

This is a stylised grade fitted to one reference scene. It may hide detail in deep shade. Selection uses scene statistics and skips detected people and large detected subjects. Other scenes use the existing Auto path. See training/woodland.py for the fit and checks/WoodTest.java for the rendering check. No training frames are included.

## Build 14 · Interface refresh
The welcome screen, viewfinder, editor, presets, crop tools, export and settings share a warmer charcoal palette and gold controls. In Adjust, drag the grip at the bottom of the photo to expand or hide the tools. Tap the question mark for optional feedback. See [DESIGN.md](DESIGN.md) for the visual system.

## Build 13 · Adjustable composition guides
Open Guides, select a pattern and tap Adjust guide. Drag to move, pinch or tap + and − to resize, then Lock. Rotate turns the pattern 90°. Reset restores the default placement and Cancel discards changes. Each guide remembers its placement on this device. In Scout, positions are relative to the crop.

Frame in a Frame stays still. Tap Fit once in Adjust guide to detect a doorway or window from one preview frame. If the edges are unclear, the existing placement stays in place. Guides only appear in the viewfinder.

## Build 12 · Presets
Choose Presets beside Film before capture or open Presets in the editor. Normal clears the grade. Honey, Blue hour, Soft matte and Ink are editable starting points. Camera thumbnails preview the grade and the live view shows film only. The full preset applies on capture.

Use Save current edits to keep a named preset locally. Edit lets you rename it, replace its settings or delete it. Presets include film, curves, colour, detail and manual Relight. Crop and brush marks stay on the destination image. Automatic lighting maps are specific to each photo and excluded. Older My looks slots appear in Presets.

## Build 11 · Camera and studio
Swipe between Photo, Director and Scout. Timer cycles through off, 3 and 10 seconds. Grid recalls the last guide. Level works independently. Tap to focus in Photo or Director and slide beside the focus point when exposure compensation is supported. Pro appears on compatible lenses. Setting ISO or shutter switches both to manual until restored.

In Scout, the bright window is the saved crop. Hold the white zoom reading for crop sizes and drag inside the window to recompose. Swipe outside the window to change modes. Tap Rescan to return to automatic framing. These are digital crops. Tap the active film again to change strength.

Drag the editor handle down to hide controls or up to expand. Swipe vertically on the unzoomed image to select a setting and horizontally to adjust it in Light, Colour, Mixer or Detail. Curves and colour wheels retain their own controls. Long-press Undo for history or open the three-dot Studio sheet for history, copy/paste, framing and spot removal. Copy carries colour and film settings across photos. Spot removal blends neighbouring pixels for small blemishes. Build 17 keeps brush marks through crop changes.

Export lets you choose maximum, 2560 or 1440 px long edge and JPEG quality. These limits only downsize. Save full original bypasses processing.

Camera → More opens Settings. Autosave keeps one private draft including the photo and latest adjustments. Opening another photo replaces it. Resume or delete it in Settings. Undo history is session-only. Live camera behaviour and device-specific controls need physical device testing.

## Build 10 · Choose device sign-in or guest access on first launch. Android verifies your screen lock at each new launch if enabled. Returning from the background does not relock FRAME. This is local access only. Read the [privacy policy](PRIVACY.md) and [terms](TERMS.md).

In Adjust → Curve, choose RGB, Red, Green or Blue. Tap to add points and drag to position them. Reset affects only the selected channel. The graph and renderer use the same cubic Bézier interpolation. Auto compares the original with four candidates using NIMA and penalties for lost detail, low contrast and extreme exposure.

Source preview · Build 9 · In the editor, tap Help for up to three observations about the original image. Close keeps your edits intact. Apply Auto replaces adjustments and keeps the film choice. Auto uses a soft region around detected subjects and graduated corrections for bright edges. These are estimates, not pixel segmentation. Saved looks omit image-specific light maps.

Build 8 appears as FRAME on Android. Golden Ratio Grid uses 38.2% and 61.8% divisions. Golden Spiral is a separate curved guide. In build 13, Frame in a Frame stays fixed until adjusted.

An offline camera and photo editor for Android 10 and newer. The signed 0.7 preview updates 0.6 in place with its existing application ID and signing certificate. Photos already saved in Pictures remain available. The app requests camera access. Photos stay on your device. You can open a photo with the system picker even if camera access is denied.

## Before the shutter · 0.7

Open **Guides** below the camera, swipe through the diagrams and tap one for a short shooting tip. Flip rotates the pattern by 180 degrees. Off removes the guide. The selected diagram appears on the camera preview and inside a locked Scout crop. Guides never appear in your JPEG.

The thirteen guides are rule of thirds, golden ratio grid, frame in a frame, golden spiral, symmetry, leading lines, diagonals, triangle, negative space, horizon, portrait, reflection and S curve. These are visual aids. Director and Scout still make their own subject and crop recommendations.

Open **Film** to choose Clean, Chrome, Portra, Coast or Noir and set strength. Both camera selections are remembered. Live colour uses a lightweight hardware colour transform. After capture the full recipe adds tonal detail and effects such as grain. Imported photos start clean. The original JPEG is always available for unfiltered export.

The editor now opens on **Adjust** with all tools visible. **Relight** places a local light. **Compare** gives the edited RGB histogram its own space below the image. The divider changes the view without recalculating the graph. The histogram button hides or restores it. The graph is on by default for new installs and respects your saved preference.

## Scout scoring and tracking

FRAME's own 24 → 16 → 1 neural ranker uses brightness, contrast, saturation, fine edges, colour cast and clipping measured over four regions. The app evaluates a 5 × 5 grid, excluding likely central glare. NIMA reranks up to three finalists including the centre when eligible. Director also uses the small model when comparing recognised objects. Face and tap priorities remain intact.

### Model and evaluation

The neural weights were trained from scratch with Adam on within-image deviations from the average NIMA score. Training used 16,200 crops of 1,800 photos sampled from the training split of [fast.ai Imagenette2-160](https://github.com/fastai/imagenette). No user photos were used. The model is distilled from a pretrained teacher. This is a small, object-centric dataset with limited coverage of photographic styles.

On 200 separate validation photos with nine candidates each, the small model alone agreed with NIMA on 60.93% of pairs and selected its favourite on 45 of 200 photos. Mean NIMA score was 3.423 for its choices, 3.355 for centre crops and 3.376 across all candidates. These numbers measure the student's agreement with the teacher. They do not evaluate the complete 25-position mode or human preferences.

To reproduce, extract Imagenette2-160 and create an empty working directory outside the project. From the project root with ai-edge-litert, NumPy and Pillow installed, run

    python training/score_crops.py /path/to/imagenette2-160 /path/to/work
    OPENBLAS_NUM_THREADS=1 python training/fit_crops.py /path/to/work

Run `python training/track.py /path/to/work` to fit the independent match-confidence classifier. Training uses patches from the first 1,000 photos with simulated zoom, exposure, noise and displacement plus random high-frequency patterns. This does not retrain EfficientDet or NIMA.

To reproduce the scale replay, run checks/Eval25.java with the production classes and Kotlin standard library on the classpath and the work directory as its argument. It generates 10 frames per validation photo with a centred patch moving one pixel per frame while magnification increases to 2×. The scale matcher stayed within four pixels (Manhattan distance on a 120 × 160 grid) on all frames for 189/200 photos. This tests simulated motion in a fixed scene. Physical device tests are pending.

The second script regenerates CropWeights.kt. Compile checks/CropParity.kt with the same production Kotlin files in checks/run.sh and pass the work directory to CropParityKt. The largest absolute deviation from Python on 1,800 test crops was below 0.000001.

## New in 0.5

- Camera zoom shortcuts adapt to the active camera. Tap the white value to reset.
- **Film** now offers four adjustable interpretations of camera colour and contrast before shooting. Chrome draws on the Fujifilm X100VI, Portra on the Canon EOS R5, Coast on the Sony α7 IV and Noir on the Leica M11 Monochrom. These are creative recipes. No manufacturer profiles or optical simulation are included. Set Noir to 100 for pure monochrome. Clean removes the preset while keeping manual adjustments.
- **Relight** adjusts a feathered circular region. Move it on the photo and change the brightness and radius. **Compare** has a draggable before/after divider.
- **Save as…** uses the Android document picker. If gallery export fails the editor retains your changes and offers alternate destinations and a 2 MP retry for edits. The app reports a full destination only for an explicit no-space error. Unsaved edits remain in memory and can be lost if Android terminates the app.
- Android UI tests used Robolectric with a simulated media provider, including rejected gallery access followed by successful alternate JPEG export. Physical camera and vendor gallery behaviour remain unverified.

## Try it

1. Choose **Director**. The white brackets stay fixed. Pan slowly to bring the small gold dot to the centre. A chevron points towards distant suggestions. If the dot disappears, tap the subject or tap the zoom value to start over. The shutter always stays under your control.
2. Tap **Auto zoom** to disable automatic cropping. A pinch takes over zoom, **Photo** turns off recommendations and the FRAME mark replays the tutorial.
3. Capture a photo or use the gallery icon. Tap **Auto** to start with a suggested grade. You can also start directly in the Light panel. Hold the preview to compare with the original, pinch for detail or tap the histogram icon to inspect the RGB distribution.
4. Tap a tool, then scroll within each panel. Drag a slider, wheel or curve point. Double-tap the slider value to reset it. The arrows undo and redo changes. The three-dot menu has history, reset and learning controls.
5. **Save** writes to Pictures/FRAME. For an edited capture choose the original JPEG or an edited copy. To keep both, save twice. An imported image is always exported as a new JPEG. Wait for confirmation before leaving the editor.

| Panel | Adjustments |
| --- | --- |
| Light | Exposure, contrast, highlights, shadows, whites, blacks |
| Colour | Warmth, tint, vibrance, saturation |
| Curve | Three draggable control points at quarter, half and three-quarter brightness |
| Mixer | Hue, saturation and luminance for eight colours |
| Grade | Hue, amount and luminance for shadows, midtones and highlights, plus blending and balance |
| Detail | Sharpening, texture, vignette and grain |

There are 61 adjustment values. Hue needs a nonzero tone amount. The look decoder accepts older 46-value recipes, but Android keeps each preview’s settings separate. Three named looks can be saved.

## How recommendations work

| Component | Implementation and boundaries |
| --- | --- |
| Subjects | EfficientDet-Lite0 runs locally through LiteRT. Android FaceDetector checks for faces. Manual taps take priority. The detector has a limited vocabulary, so trees and wardrobes depend on visual contrast or a tap. |
| Reflections | A logistic classifier trained on simulated patches plus clipping and brightness checks filters likely glare. Reflected faces, pale objects and dim reflections remain difficult. |
| Tracking | A scale search complements up to nine high-contrast patches voting on subject motion. A one-pixel dead zone suppresses jitter on the tracking grid. After three missed matches the guide pauses for manual selection. Featureless surfaces, fast pans and large scale changes can still break lock. |
| Composition | The pretrained MobileNet NIMA model rates up to three candidate crops when multiple objects compete. Detection confidence, position and area also matter. At steady lock, NIMA compares the frame and proposed crop. A materially worse crop is skipped. Digital zoom is capped at 1.45× and depends on camera limits. |
| Auto | Whole-frame and subject tones, neutral colours and saturation determine a starting correction. NIMA compares five versions on a 224 × 224 preview. Small score differences favour the base correction. A Basic label indicates the fallback if NIMA fails. Aesthetic predictions reflect training preferences and may disagree with yours. |
| Personal Auto | Off by default. Under **⋯ → Enable personal Auto**, opt in to learning from a manually corrected save. The first qualifying save per open photo contributes five scene statistics and ten bounded Light and Colour adjustments relative to standard Auto. Local kernel regression gives greater weight to recent, similar scenes. Up to 48 examples are retained without photos. Pause or clear them at any time. Tap Auto again to use new settings. |

The app has no network permission. It uses Camera2, conventional sRGB processing and JPEG output. The preview is downsampled. Edited export processes strips up to 13 MP or a lower memory-dependent limit. Pixel-scale detail can differ across sizes. Digital zoom cannot restore missing sensor detail.

## Checks

- checks/Layout7.java is a Robolectric 4.14.1 / JUnit 4 regression test. Use the application classes, LiteRT, Android SDK stubs and Robolectric native graphics with a test.jpg fixture in the working directory. It selects every guide, verifies Flip and Film selection and compares the actual histogram pixels at three divider positions on Android API 33. It also checks hiding and restoring the histogram.

- Run `bash checks/run.sh` with a JDK and the Kotlin compiler. The JVM checks include simulated wardrobe reflections, 126 frames of jitter, subject loss and reselection, aesthetic ranking, local learning, every adjustment and strip boundaries. A second test replays 24 synthetic pans with random noise and brightness variation across 792 frames.
- Run `python checks/models.py path/to/FRAME.apk path/to/person.jpg` with ai-edge-litert, Pillow and NumPy. Use a clear photo containing a person. This loads both models directly from the APK and checks model outputs, repeated inference and variants of the image.
- `checks/EditorSmoke.kt` is an Android instrumentation probe for a disposable emulator. Compile it separately with the app classes and SDK on the classpath. Use the package studio.frame.smoke and a test asset person.jpg. Sign both packages with the same test key. Run `adb shell am instrument -w studio.frame.smoke/studio.frame.smoke.EditorSmoke` after installing both and granting camera permission. The probe exercises the editor, writes screenshots under app-specific external files, and requests a copy in Pictures/FRAME. Verify that copy separately.
- For a physical-device check, compare the same wardrobe with the reflected window visible and covered. Try a white object, a pan, tapping a textured handle and the front camera. Compare original and edited photos at full size. Simulator tests cannot establish real-world accuracy or camera performance.

## Build

Open the folder containing settings.gradle in Android Studio with JDK 17 and SDK 35. Run `./gradlew assembleDebug` on macOS or Linux, or `gradlew.bat assembleDebug` on Windows. The output is under app/build/outputs/apk/debug. The manual Android preview workflow is also available in GitHub Actions. Each build environment may have a different debug signing key. No private signing key is stored here. The distributed APK uses the Kotlin compiler and Android SDK tools directly. Its application ID is studio.frame.director.preview4.

## Model provenance

- See app/src/main/assets/Models.txt, LiteRT-LICENSE.txt and NIMA-LICENSE.txt. EfficientDet-Lite0 detection metadata v1 is unmodified. The NIMA weights are from [idealo/image-quality-assessment](https://github.com/idealo/image-quality-assessment), converted to float16 LiteRT weights. The networks are pretrained.
- Run `python training/train.py` with NumPy to reproduce the separate glare model. With seed 7251 and 8,000 synthetic training patches the classifier alone flagged 940 of 1,000 simulated glare patches and falsely flagged 83 of 1,000 other simulated patches on a generated holdout. The app also applies conservative thresholds.
- `training/convert_nima.py` records the conversion and two fidelity checks. Run in a scratch folder with TensorFlow 2.18.1, Pillow, the original weights and a test photo. The original weights and test image are excluded from the repository.

No licence is granted here for public distribution of the original FRAME source.
