# Mandatory device tests (not run yet - the code was written without an Android SDK/device)
Mark each item after you verify it on a real phone (also on a low-end one).
- [ ] 1 install  - [ ] 2 first launch  - [ ] 3 create VM  - [ ] 4 allocate disk/RAM
- [ ] 5 boot Kali  - [ ] 6 root in guest (sudo -i)  - [ ] 7 run Linux commands
- [ ] 8 apt install  - [ ] 9 stop  - [ ] 10 start again  - [ ] 11 data persists
- [ ] 12 backup  - [ ] 13 restore  - [ ] 14 files (9p share, import/export)  - [ ] 15 low-end phone
Unit tests: `./gradlew test` (ANSI parser, file sandbox).
Build: `./gradlew assembleDebug assembleRelease bundleRelease`
