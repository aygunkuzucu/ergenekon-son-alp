# Ergenekon – Son Alp: Audio Device Compatibility QA Checklist (Phase 20)

> **Status:** Pending physical device testing (not verified on JVM).  
> Automated unit and Robolectric tests validate deterministic state machines, focus generation tokens, route-reset guards, soft-duck scaling, and mixer safety, **but cannot substitute for real Android AudioFlinger, Bluetooth stacks, telecom interruptions, or hardware acoustic routing**.

## Pre-Test Setup
- Install a **debug build** (`app-debug.apk`) with `BuildConfig.DEBUG == true`.
- Open the Pause menu and enable the debug-only **Runtime Diagnostics** overlay to observe:
  - `thr` (mixer thread alive), `tracks` (`<= 1`), `voices` (`<= 8`)
  - `sess` (focus session active), `duck` (soft-duck active), `focus` state
  - `req`, `deny`, `stale`, `resets`, `fail`, `lastErr`, `writeErr`, `partial`, `zeroRetry`, `dropped`
- Confirm background music remains permanently silent/disabled (`isMusicEnabled == false`).

## Test Matrix

| # | Scenario | Target / Hardware | Expected Behavior | Result |
|---|----------|-------------------|-------------------|--------|
| 1 | Legacy AudioFocus API | Android 7.0–7.1 (API 24–25) | Legacy `requestAudioFocus(STREAM_MUSIC, AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)` grants focus on first SFX; ducking lowers SFX volume (~35%) without flushing; `pause()` abandons focus cleanly; no crashes or `NoSuchMethodError`. | `[ ]` Pending |
| 2 | Modern AudioFocusRequest API | Android 8.0–12L (API 26–32) | `AudioFocusRequest` (`USAGE_GAME`, `CONTENT_TYPE_SONIFICATION`, `setWillPauseWhenDucked(false)`) acquires/abandons cleanly; `stale == 0` in normal flow; no lingering focus after app backgrounding. | `[ ]` Pending |
| 3 | Modern Receiver Export Rules | Android 13+ (API 33+) | `ACTION_AUDIO_BECOMING_NOISY` registered with `RECEIVER_NOT_EXPORTED`; no `SecurityException` on launch, pause/resume, or process restart. | `[ ]` Pending |
| 4 | Wired Headphones | 3.5mm / USB-C wired headset | Route updates to `WIRED_HEADSET`; SFX plays cleanly with low latency, no pops/clicks, and `tracks <= 1`. | `[ ]` Pending |
| 5 | Bluetooth A2DP | Standard BT earbuds/headphones | Route updates to `BLUETOOTH`; audio plays cleanly with no stuttering or mixer deadlock; `partial` and `zeroRetry` remain bounded. | `[ ]` Pending |
| 6 | Bluetooth SCO | BT headset in voice/HFP mode | No `AudioTrack` crash or runaway track creation (`fail == 0` or bounded backoff recovery); returns cleanly when SCO ends. | `[ ]` Pending |
| 7 | Bluetooth LE Audio | LE Audio headset (`TYPE_BLE_HEADSET` / `TYPE_BLE_SPEAKER`) | Route reports `BLUETOOTH`; connect/disconnect triggers safe route reset (`resets` increments) and resumes cleanly on next SFX. | `[ ]` Pending |
| 8 | Incoming Phone Call | Cellular / VoIP incoming & active call | `AUDIOFOCUS_LOSS_TRANSIENT` silences and flushes active SFX; no SFX plays during call; post-call return resumes cleanly on next fresh SFX without replaying old cues. | `[ ]` Pending |
| 9 | Notification Interruption | Short high-priority notification chime | Soft-duck (`duck=true` on API 24–25 or OS ducking on API 26+) attenuates active SFX without killing/flushing gameplay cues; restores full volume afterward. | `[ ]` Pending |
| 10 | Alarm Interruption | System alarm firing over gameplay | Focus loss halts and flushes SFX cleanly; dismissing alarm allows fresh playback after resuming gameplay; no stuck mute state. | `[ ]` Pending |
| 11 | Rapid Unplug / Replug | Wired/BT headset toggled 5× rapidly | `ACTION_AUDIO_BECOMING_NOISY` and `AudioDeviceCallback` increment `resets` safely; `tracks` stays `<= 1`; `thr=true`; zero duplicate mixer threads; no ANR or crash. | `[ ]` Pending |
| 12 | Background / Foreground Transitions | Home / Recents / Lock / Unlock × 10 | `pause()` abandons focus (`sess=false`); delayed `AUDIOFOCUS_GAIN` during backgrounding is rejected (`stale` increments if delivered); foreground resume requires fresh focus request on next SFX. | `[ ]` Pending |
| 13 | Repeated Pause / Resume | Pause & Resume gameplay 20× in combat | Audio stays responsive, zero leaked `AudioTrack` instances (`tracks <= 1`), no stale SFX replay on resume, `isMusicEnabled` remains false. | `[ ]` Pending |
| 14 | Long Combat Stress Session | 20+ min Endless / Boss fight with dense SFX | Overlapping slash/hit/crit/lightning/boss cues stay clean under 8-voice priority replacement; no `-12` / `-20` AudioFlinger exhaustion; stable frame times and memory; `writeErr == 0`. | `[ ]` Pending |

## Sign-Off Record
- Device Model / OS / API: `___________________________`
- Audio Accessories Tested: `___________________________`
- Build Variant / Date: `___________________________`
- Tester Notes / Diagnostics Capture: `___________________________`
