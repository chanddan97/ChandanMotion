# ChandanMotion — Pro Coder & Motion Graphics Studio

**Developed by Chandan Das**

100% Free, Offline Android Motion Graphics Studio powered by a Two-Step Claude Workflow, Cartesia/Custom Voice Auto-Sync, Interactive Canvas Tap-to-Edit, and on-device H.264/AAC MP4 Export.

## Features
- **Animated Splash & Coder Studio UI**: 60fps animated studio background, spring touch buttons, and `"Developed by Chandan Das"` golden shimmer splash.
- **Two-Step Claude Integration**: Step 1 Scene Plan (`bm: "plan"`) -> Step 2 Full Motion JSON with `img1..imgN` photo attachment + Auto Clipboard Detection on return from Claude.
- **22 Studio Looks & 8 Bundled Bangla/Coder Fonts**: `Hind Siliguri`, `Baloo Da 2`, `Anek Bangla`, `Galada`, `Noto Sans/Serif Bengali`, `JetBrains Mono`.
- **11 Subtitle Styles**: Word Box, Pop Word, Karaoke, Glow Karaoke, Bold Viral, Yellow Bar, Bubble, Neon, Black Box, Clean.
- **Interactive Tap-to-Edit & `{ } Code` Studio**: Tap & drag elements on Canvas, adjust Scale/Pan/Color, or edit raw JSON live.
- **Offline Voice Auto-Sync (`মিলিয়ে দিন`)**: Decodes MP3/WAV/M4A via `MediaExtractor`/`MediaCodec` and aligns scene & word timings to natural speech pauses without any paid API key.
- **Built-in Demo Video Guide**: Start-to-finish tutorial video embedded right inside the app (`res/raw/demo_guide.mp4`).
- **720p / 1080p MP4 Export**: On-device `MediaCodec` + `MediaMuxer` with procedural SFX mixing.

## Build (On-device Termux)
```bash
./build.sh
```
