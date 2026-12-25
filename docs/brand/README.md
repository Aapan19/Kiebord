# NBoard Plus identity

## Concept
A single paper keycap with a monoline ন and a coral plus seated in a round bite at the top-right corner. It says keyboard, Bangla and "Plus" with three shapes.

Rejected alternative: a split N/ন monogram. Two scripts in one glyph turns to noise at 24 dp.

## ন geometry (108 grid, stroke 4.5, round caps)
- Matra: (38,47) to (64,47)
- Stem, on the RIGHT: (59,47) to (59,70)
- Arch: from (59,62) up and left, peak (49,52.5), down to (43.8,64.8)
- Knot: filled circle at (44.2,64.6), radius 3.6
- 24 dp version: same skeleton, stroke 5.6

The original spec (left stem, arch to the right) draws something close to a Latin "n". The real letter was followed instead.

## Checks
- Safe zone: farthest foreground point 30.97 dp from (54,54); limit 33.
- Monochrome: single fill with cut-outs; ন and plus read at 36, 72 and 144 px. Please also check on a device.

## Adjustments to the spec
- Keycap is 52×52 (not 54) with radius 14.
- Boolean shapes are baked into evenodd paths (no SVG mask), so SVG and Android vectors match. They are fine polylines traced at 40× resolution.
- mark.svg uses an ink keycap for light surfaces; mark-on-dark.svg is the paper one.
- Notification and in-app PNGs are in drawable-xxxhdpi (plus -night variants). In plain drawable/, 96 px would be treated as 96 dp.
- Wordmark is Inter SemiBold; the Bangla name is GNU FreeSans, slightly emboldened. Both are converted to paths. FreeSans draws its ন without the knot; reset the name in Noto Sans Bengali or Hind Siliguri if you want it to match.

## Wiring
Copy feature/ime/src/main/res into the repo, then set in the app manifest:
android:icon="@mipmap/ic_launcher"
If the manifest lives in another module, move the mipmap and launcher drawables there.

Files: mipmap-anydpi-v26/ic_launcher.xml, drawable/ic_launcher_foreground.xml, ic_launcher_background.xml, ic_launcher_monochrome.xml.

## Hero art prompts (optional)
The store graphics here are built from the vectors; no image model was used.

Feature graphic (1024×500):
"Flat vector illustration, editorial style, for a privacy-first Bangla keyboard app. Deep ink-navy background (#0F1A24). Center-left: a large blank rounded-square paper keycap (#F6F1E7) with a small coral plus (#F2603B) at its top-right corner. A loose grid of small flat blank keycaps in muted paper tones fading toward the edges. Subtle emerald (#0E8A6E) accent lines. No gradients, shadows, glow, 3D or text. Generous negative space on the right. Calm, modern South Asian, not folkloric."

Social preview (1280×640):
"Same palette and style. Centered blank paper keycap with coral plus on ink-navy, a small row of muted keycaps underneath. No text, generous margins."

Composite the SVG mark on top; don't let the model draw ন.
