# PocketAgent

A mobile agentic IDE for Android. An AI agent works through Termux on your own phone, or through an SSH server.

Made by [ZentralOffc](https://zentral.my.id). Bahasa Indonesia: [README.id.md](README.id.md).

## Status

Early version. The UI was rewritten in this release and has not been tested on a device yet. Expect bugs.

What is in it:
- Agent chat with 7 tools, 3 permission tiers, multiple saved chats, and attachments (photo, video, file, camera photo).
- Termux (`RUN_COMMAND`) and SSH execution backends.
- Bring your own key. A fresh install has no provider: add Gemini, OpenAI, DeepSeek, OpenRouter, or a custom OpenAI-compatible server first.
- Skills (`SKILL.md`) installed from inside the app by link or zip, no terminal needed.
- File browser, WebView preview with console, a real terminal tab, GitHub sign-in through `gh`.
- English and Indonesian, plus light, dark and system themes.

## Provider logos

The app looks for the real brand images in `app/src/main/res/drawable/`. Add them yourself under these names, otherwise a letter tile is shown:

`provider_gemini.png`, `provider_openai.png`, `provider_deepseek.png`, `provider_openrouter.png`

## Build

Android Studio (Ladybug or newer): open the project folder, wait for Gradle sync, then Run. Minimum Android 8.0 (API 26).

Without a PC: upload `PocketAgent.zip` and `.github/workflows/build-from-zip.yml` to a GitHub repository. Actions builds a debug APK.

Install Termux from F-Droid, not the Play Store.

## License

Apache License 2.0. See [LICENSE](LICENSE).

You may use, modify and redistribute this code, including in commercial products. Keep the [NOTICE](NOTICE) file, credit
**ZentralOffc (https://zentral.my.id)** as the original author, and mark files you changed.

The license covers code only. The name "PocketAgent", the logo, and the `pocketagent-bot` GitHub account are not licensed.
Do not use that bot account for builds that are not official releases.

## Co-authored-by

Official builds add a `Co-authored-by` trailer to every commit the agent makes, and it cannot be turned off.
Forks may decide for themselves, but must not use the `pocketagent-bot` identity in the trailer.

## Security

API keys are stored encrypted with the Android Keystore. Never commit keys, tokens, or a release keystore.
Report vulnerabilities through a private issue or the contact at https://zentral.my.id.
