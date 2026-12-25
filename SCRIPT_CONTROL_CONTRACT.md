# My Teacher — Script Control Contract

This document describes the script fields currently parsed by the Android app. It is a contract for real playback, not a demo script. A field being parsed does not by itself guarantee that every device/model can render it perfectly; verify the relevant animation, imported asset, and Android TTS voice on the target phone.

## JSON structure

```json
{
  "lesson": "Lesson title",
  "events": [
    {
      "time": 0,
      "dialogue": "नमस्कार विद्यार्थियों।",
      "voice": "hindi",
      "voice_name": "",
      "voice_speed": 1.0,
      "voice_pitch": 1.0,
      "voice_volume": 1.0,
      "pause_before_ms": 500,
      "delivery": "natural",
      "expression": "explaining",
      "gesture": "talk_with_hands",
      "gaze": "camera",
      "teacher": "on"
    }
  ]
}
```

## Parsed event fields

- `time`: event start time in seconds; events must be ordered by non-decreasing time.
- `dialogue`: spoken text, sent to Android TextToSpeech.
- `voice`: `hindi`, `english`, or `natural` (Hindi preference); `hinglish` currently selects Hindi TTS and is not a separate bilingual neural voice.
- `voice_name`: optional exact installed Android TTS voice name for the selected language. If unavailable, the app chooses an installed offline voice of the same language when possible.
- `voice_speed`, `voice_pitch`: values are clamped to 0.5–2.0.
- `voice_volume`: values are clamped to 0.0–1.0.
- `pause_before_ms`: pause before the dialogue, clamped to 0–10,000 ms.
- `delivery`: `natural`, `questioning`, `serious`, `motivational`, `storytelling`, or `emotional`; these currently adjust TTS rate/pitch only. They do not create human-recorded acting or expressive neural prosody.
- `expression`: facial expression name, including neutral, serious, thinking, smiling, explaining, motivating, confused, smirk, happy, laugh, sad, crying, pain, angry, contempt, disgusted, surprised, fear, and scream.
- `gesture`: mapped body/gesture action, including welcome/open_palms, point_at_board, counting, nod, thumbs_up, write_on_board, talk_with_hands, point_one_hand, listen, listen_answer, walk_and_talk, and natural_motion.
- `gaze`: camera, board, or listen.
- `teacher`: on/show/visible or off/hide/hidden.
- Other parsed board/media fields: `board_action`, `board_text`, `target`, `colour`, `media`, `page_number`, `page_count`, `board_layout`, `media_uri`, `value`, `value2`, and `board_index`. Their behavior depends on the corresponding board/media handler.

## Important limits — do not treat these as completed features

- Android TTS is not guaranteed to sound like a natural human recording. Available languages, voice names, quality, and network/offline behavior depend on the phone's installed TTS engine.
- Hinglish is not yet true code-switching between Hindi and English voice models.
- Delivery presets are rate/pitch adjustments, not full emotional performance controls.
- Exact phoneme-level lip sync, a pen physically attached to the teacher's hand, and real pen-stroke handwriting are not established by these script fields.
- Unknown or unsupported script commands must be reported as unsupported; never silently present a placeholder animation as successful execution.
- Final confirmation requires a successful APK build and playback tests on the target Android phone, including imported photo/PDF/video and recorded MP4 audio.
