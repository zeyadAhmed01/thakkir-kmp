# Contributing to Thakkir

Start with the [local build](README.md#build). Keep shared behavior in `shared` and Android APIs in `androidApp`. Use synthetic records when reproducing a problem.

- For a behavior change, include a regression test. Run the Kotlin host suite and the [Node checks](README.md#additional-pc-checks). Report device model, Android version, locale and test results without device identifiers or personal data.
- Check changed screens in English and Arabic, light and dark themes and larger text. Test Back, rotation, screen reader labels and narrow layouts. Keep alerts opt-in.
- For storage changes, commit Room schemas, test upgrade and reopen, and preserve the preview, conflict and recovery behavior of imports.
- For a dependency change, review its redistribution terms, refresh the [inventory](androidApp/src/main/assets/licenses/modules.txt) and include any required notices. The release build checks the resolved module list.
- For religious text changes, include the source, edition, stable reference and redistribution permission. Preserve identifiers and document reviewer decisions. Never normalize displayed Quran text. Review the [source register](docs/CONTENT.md) before updating digests.

Submit a focused pull request with the change, tests and remaining limitations. Keep keys, cloud configuration, private backups, device logs, screenshots of personal data, generated packages and local SDK paths out of Git. Contributions to original code and documentation use the [project license](LICENSE).
