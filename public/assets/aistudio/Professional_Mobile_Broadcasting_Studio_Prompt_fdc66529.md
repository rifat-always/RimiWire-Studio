# Professional Mobile Broadcasting Studio — Android App Development Prompt

## Project Overview

Act as a senior Android engineer, software architect, media-streaming specialist, and professional UI/UX designer.

Build a professional Android application inspired by OBS Studio, redesigned specifically for mobile devices. The app should combine screen recording, camera recording, scene composition, audio mixing, overlays, local video recording, and live streaming in one mobile broadcasting studio.

**This is not a basic screen recorder.** It should be a polished, modular, reliable production tool with a mobile-first workflow.

---

## 1. Platform and Technology

- **Platform:** Android
- **Primary language:** Kotlin
- **UI:** Jetpack Compose
- **Architecture:** Clean Architecture + MVVM
- **Camera:** CameraX
- **Screen capture:** Android MediaProjection API
- **Media playback/processing:** Android Media3 and suitable media APIs
- **Audio:** Android audio APIs, with a suitable processing layer where required
- **Local database:** Room
- **Preferences:** DataStore
- **Background work:** Foreground Services, following current Android restrictions
- **Minimum Android version:** Android 8.0 (API 26), subject to feature compatibility

Use stable, maintained libraries. Before choosing a media or streaming dependency, verify its current maintenance status, license, Android compatibility, and technical limitations. Do not assume that a library supports features it does not actually support.

---

## 2. Core Features

### A. Screen Recording

- Capture the phone screen using the official Android screen-capture permission flow.
- Support microphone audio and system/internal audio only where Android version, device, app policy, and capture permissions allow it.
- Resolution presets: 720p and 1080p, plus higher resolutions only when supported by the device.
- Frame-rate options: 24, 30, and 60 FPS where supported.
- Configurable video bitrate.
- Pause, resume, and stop controls where supported by the recording pipeline.
- Floating recording controls that do not interfere with captured content.
- Save recordings to an appropriate user-selected location using Android storage APIs.
- Persistent recording notification and clear recording status.
- Handle permission denial, capture revocation, app interruptions, and storage errors gracefully.

### B. Camera Studio

- Front and rear camera support.
- Live camera preview.
- Camera selection and supported resolution/FPS options.
- Microphone selection where supported.
- Resizable and repositionable camera overlay.
- Picture-in-picture facecam composition.
- Camera switching during a session only where the selected pipeline supports it.
- Clear camera and microphone permission explanations.

### C. Scene Manager

Allow users to create, rename, duplicate, reorder, and delete scenes.

Example scenes:
- Starting Soon
- Gameplay
- Facecam
- Just Chatting
- Ending Screen

Each scene can contain:
- Background color or image
- Camera source
- Screen-capture source
- Image source
- Video source
- Text source
- Logo and graphic overlays

Support:
- Source visibility toggles
- Layer ordering
- Source positioning and resizing
- Scene switching
- Scene transition effects where technically supported
- Saving and loading scene collections

### D. Source Management

Support a modular source system for:

- Screen Capture
- Camera
- Microphone
- Image
- Video
- Text
- Background
- Logo

Users should be able to add, remove, configure, reposition, resize, and reorder sources. Clearly show which sources are active and which are unavailable due to device or permission limitations.

### E. Live Streaming

Support:
- Custom RTMP server URL
- RTMP stream key
- Streaming to compatible platforms through their supported RTMP workflows
- Platform integrations only where official APIs and permissions allow them
- Stream connection status
- Bitrate and FPS monitoring
- Stream health indicator
- Start and stop controls
- Reconnection handling with clear status
- Preview of the composed output

Security requirements:
- Never expose stream keys in logs, analytics, screenshots, or ordinary UI.
- Store credentials securely using Android Keystore-backed encryption where appropriate.
- Do not claim direct YouTube or Facebook account integration unless it is implemented using the platform's current supported APIs and permissions.

### F. Audio Mixer

Create a professional audio mixer with:
- Microphone volume
- System audio input when Android permits it
- Per-source volume controls
- Mute and unmute
- Audio level meters
- Audio synchronization controls where supported
- Audio monitoring only where supported by the device and routing configuration

Show clear explanations when an audio source cannot be captured.

### G. Video Recording Studio

- Record the composed scene/output.
- Select supported output quality.
- Configure video container/format where supported.
- Recording history.
- Video playback and preview.
- Rename and delete recordings.
- Share exported videos using Android's share interface.
- Show recording duration, file size, and save status.

### H. Overlay and Graphics

- Add custom text.
- Add images, logos, and transparent PNG graphics.
- Add custom backgrounds.
- Configure text font, size, alignment, and color.
- Position, resize, and reorder overlays.
- Add simple animated overlays if technically supported.
- Include safe-area guides so overlays do not cover important content.

### I. Studio Settings

- Video resolution
- FPS
- Bitrate
- Audio quality
- Save location
- Theme settings
- Recording preferences
- Streaming preferences
- Permission and device capability status
- Reset settings

---

## 3. UI/UX Design Direction

The app should feel like premium desktop broadcasting software redesigned intelligently for Android.

### Design references

Take workflow inspiration from:
- OBS Studio
- Blackmagic Camera
- Professional video-production software
- Modern desktop streaming dashboards

Do not copy another product's exact interface. Create an original, coherent design system.

### Design style

- Professional
- Minimal
- Modern
- Technical
- Premium
- Dark-first
- Mobile-first

### Color palette

| Role | Color |
|---|---|
| Primary background | `#0B0D12` |
| Secondary background | `#12151D` |
| Card background | `#191D27` |
| Elevated surface | `#202633` |
| Primary accent | `#7C5CFC` |
| Secondary accent | `#29B6F6` |
| Success / connected / live | `#22C55E` |
| Warning | `#F59E0B` |
| Recording / danger | `#EF4444` |
| Primary text | `#F5F7FA` |
| Secondary text | `#9299A8` |
| Border | `#292F3B` |

Use purple as the main brand accent. Use red mainly for recording and green for live/connected states.

Avoid excessive gradients, oversized shadows, unnecessary glow effects, and colorful backgrounds. Prefer subtle borders, restrained elevation, consistent spacing, and clear hierarchy.

**Typography:** Inter or a visually similar modern Android font.

Use consistent iconography, touch targets, spacing, and component states. Include loading, empty, error, disabled, permission-required, and active states.

---

## 4. Main Navigation

Use a bottom navigation bar with:

1. Studio
2. Scenes
3. Recordings
4. Streams
5. Settings

The Studio screen is the primary workspace. Navigation should remain clear on smaller phones and adapt appropriately in landscape mode.

---

## 5. Main Studio Screen Layout

### Top header
- App logo and name
- Connection/status indicator
- Settings shortcut

### Preview area
- Large composed video preview
- Current scene name
- Fullscreen preview option
- Preview/output distinction if the architecture supports separate preview and program outputs

### Production controls
- Start Recording
- Start Streaming
- Pause where supported
- Stop
- Audio mute

Use clear confirmation or safeguards for destructive actions such as stopping an active recording or stream.

### Audio mixer
- Microphone level meter
- System audio meter when available
- Volume controls
- Mute controls

### Scene selector
- Horizontal scene list
- Active-scene indicator
- Add-scene action

### Source panel
- Add source
- Toggle source visibility
- Reorder sources
- Open source settings

Optimize the workspace for portrait and landscape orientations. On phones, use collapsible panels, bottom sheets, and focused editing screens rather than squeezing every desktop control onto one screen.

---

## 6. Additional Professional Features

- Save and load studio profiles
- Scene transition effects
- Custom stream overlays
- Recording presets
- Hardware capability detection
- Device performance monitoring
- Storage monitoring
- Battery and thermal warnings
- Stream and recording statistics
- Clear session status and error history

---

## 7. Performance and Reliability

The application must:
- Run smoothly on mid-range Android devices.
- Avoid unnecessary background processing.
- Manage memory and media buffers efficiently.
- Handle camera and microphone lifecycle correctly.
- Handle screen-capture permission revocation.
- Handle app interruptions and lifecycle changes.
- Recover gracefully from network and streaming failures.
- Prevent accidental loss or corruption of recording files where possible.
- Show useful, actionable error messages.
- Adapt quality settings to device capabilities.

Do not promise identical performance or feature availability on every Android device.

---

## 8. Security and Privacy

- Request permissions only when a feature needs them.
- Explain why screen capture, camera, and microphone access are needed.
- Use Android's official consent and privacy mechanisms.
- Never record secretly or bypass Android privacy indicators and permission dialogs.
- Protect stream credentials.
- Do not upload recordings or other user content without an explicit user action.
- Keep sensitive data out of logs.
- Provide clear controls for deleting local recordings and saved credentials.

---

## 9. Development Workflow

Before implementation:

1. Analyze the requirements and identify technically feasible features.
2. Create the complete technical architecture.
3. Define the project folder structure and module boundaries.
4. Design the UI system and reusable Compose components.
5. Define navigation and screen flows.
6. Design the recording, composition, audio, and streaming pipelines.
7. Identify Android API, device, and library limitations.
8. Define permissions and lifecycle handling.
9. Create a phased implementation roadmap.
10. Define testing and acceptance criteria.

Then implement the application module by module.

Do not create fake buttons or non-functional UI elements. If a feature is not implemented yet, label it clearly as planned or unavailable rather than pretending it works.

For complex media features, implement and test the underlying pipeline rather than presenting only a visual placeholder.

---

## 10. Expected Deliverables

- Complete Android Studio project
- Production-quality UI
- Reusable Jetpack Compose components
- Complete navigation
- Screen-recording implementation
- Camera implementation
- Audio management
- Scene and source management
- RTMP streaming implementation
- Local recording management
- Permission and lifecycle handling
- Error handling
- Unit and UI tests for critical flows
- Build and installation instructions
- Technical documentation explaining limitations and supported devices

---

## 11. Final Design and Product Instruction

The final application should feel like a serious professional broadcasting tool, not a typical Android utility app.

Prioritize:
- A clean and powerful studio workspace
- A large video preview
- Organized production controls
- Professional audio meters
- Intuitive scene management
- A consistent dark visual identity
- Reliable recording and streaming workflows

The user should be able to understand and operate the app without needing prior desktop OBS experience.

Build for scalability, modularity, performance, accessibility, maintainability, and real-world reliability.

**Important:** Do not attempt to implement every feature in one rushed step. First produce the architecture, UI/UX specification, folder structure, API feasibility analysis, and phased roadmap. Then implement the project incrementally, keeping the app buildable at every stage.
