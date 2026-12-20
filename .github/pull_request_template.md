## Summary
<!-- Briefly describe what this PR changes and why. Link related issues if any (e.g. Closes #123). -->

## Area
<!-- Mark all that apply -->
- [ ] `android/`
- [ ] `spec/`
- [ ] `web/`
- [ ] `docs/`
- [ ] `design-docs/`
- [ ] Translations / i18n

## Verification
<!-- Describe how you tested these changes (commands run, physical device/emulator checks). -->
- [ ] Unit tests pass (e.g. `cd android && ./gradlew testDebugUnitTest` or `cd web && pnpm typecheck && pnpm test && pnpm build`)
- [ ] Manually verified on device / emulator (for UI or behavioral changes)

## Screenshots / Recordings (if UI changed)
<!-- Optional: attach before/after screenshots or a short recording for visual changes. -->

## Checklist
- [ ] Changes align with `spec/rules.md`, `spec/routine.schema.json`, and `spec/test-vectors.json` (when touching domain logic or data models)
- [ ] UI strings are updated consistently across locales (`res/values/strings.xml`, `res/values-*/strings.xml`), and any new language is registered in `res/xml/locales_config.xml`
- [ ] No unrelated changes or local-only config files are included
