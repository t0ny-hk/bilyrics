<p align="center">  
<picture>
  <img src="assets/icon.svg" width="300">
</picture>
</p>

<div align="center">
  
# BiLyrics — listen and translate
BiLyrics is an Android app that brings lyrics and translations to any music player. It automatically detects the currently playing song, finds its lyrics and displays the original text alongside a line-by-line translation, making it easier to understand the music you're listening to.

[🇬🇧 English](README.md)&emsp;[🇷🇺 Russian](README.ru.md)
</div>

## Features

- Works with any player that shows a media notification (Spotify, YouTube Music, Yandex Music, VK Music and others).
- Translation into 12 languages: English, Russian, Chinese, Korean, Japanese, German, French, Italian, Arabic, Hindi, Spanish and Portuguese.
- Translation is done by Google ML Kit right on the phone. Optionally you can connect a neural network: you need the service address, a key and a model name (DeepSeek, OpenRouter, Groq, Mistral and others will do). Several services can be saved and switched.
- Manually search the LRCLIB database by song title or artist, choose a result and open its lyrics.
- History of songs with search by artist or title and filters by language; open any song again without internet.
- No ads, no analytics, no accounts.

## How it works

1. The app reads the artist and title of the playing track through Android notification access. The content of your notifications is not read.
2. The lyrics are requested from [lrclib.net](https://lrclib.net).
3. The song language is detected, and each line is translated: on the device by Google ML Kit, or by the neural network you connected. If the network does not answer, the app falls back to ML Kit.
4. The result is saved on the phone, so the next time the song opens instantly.

The API key is entered only in the app settings and is stored on the device in encrypted form.

## Screenshots

<p align="center">  
<picture>
  <img src="assets/screenshots.png" width="900">
</picture>
</p>

## Install

1. Download the latest `.apk` from the [Releases](https://github.com/t0ny-hk/bilyrics/releases) page.
2. Open the file and allow installation from this source if Android asks.
3. Launch BiLyrics and tap **Open settings**, then turn on notification access for BiLyrics.

**Android 13 and newer.** For apps installed from a file the system may show “Restricted setting”. This is normal. Open **Settings → Apps → BiLyrics**, tap **⋮** (top right), choose **Allow restricted settings**, then turn on notification access again. The app also shows these steps under “Can’t turn it on?”. Apps installed from a store do not have this limitation.

Requires Android 8.0 or newer.

## Notes for users in Russia

Some of the services the app relies on, such as certain neural-network APIs, may only be reachable from Russia through a VPN. If translation by a neural network fails, check your connection and the VPN first. The app then falls back to on-device translation with Google ML Kit.

## Privacy

The developer does not collect any user data. Details: [PRIVACY.md](PRIVACY.md). The policy is also available in the app: Menu ⋮ → About → Privacy policy.

## Support the project

BiLyrics is free and has no ads. Support is voluntary and does not unlock anything.

- Boosty: https://boosty.to/tonyhk/donate
- Tribute: https://web.tribute.tg/d/W4I
- USDT (TON) and TON: `UQAQrvuFrchuVdhX-6QQf3ZFt3dAC9yqLVy09dLIoAqyl4w-`
- USDT (TRC20): `TWpdSnxAKUux3DiZvoUofXrfuSvaTTsQz5`
- BTC: `bc1qx5nwe8kpqwpykt0gqv45u3acg39ygx9wn8202a`
- ETH: `0x7737e945B9622Ca7171E010a530579BD37322475`

Send funds only in the network shown: a transfer in a wrong network cannot be returned.

## Contact

For any questions, please write to bilyrics.app@gmail.com.

The lyrics belong to their rights holders. Rights holders can write to the same address.

## License

The source code is distributed under the [MIT](LICENSE) license. Third-party components keep their own licenses (see “Third-party licenses” in the app).
