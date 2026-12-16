# Producing libqemu.so (required, not shipped)

The app runs `qemu-system-aarch64` and `qemu-img` as child processes from `nativeLibraryDir`.
Android only allows executing files that were installed with the APK, so both binaries (and every
shared library they need) must be packaged as `lib*.so` in `app/src/main/jniLibs/arm64-v8a/`.
No root is required. KVM is not available to apps, so QEMU runs in TCG (software) mode and is slow.

## Steps (on a Linux PC, official Termux build system = reproducible NDK build)
1. `git clone https://github.com/termux/termux-packages && cd termux-packages`
2. `./scripts/run-docker.sh ./build-package.sh -a aarch64 qemu-system-aarch64-headless qemu-utils`
   (package names may change; check `packages/` in that repo). Output .deb files are in `output/`.
3. Extract them: `for f in output/*.deb; do dpkg-deb -x $f root; done`
   The prefix is `root/data/data/com.termux/files/usr`.
4. Install `patchelf` and `binutils`, then:
   `python3 vm/scripts/collect_qemu.py root/data/data/com.termux/files/usr app/src/main/jniLibs/arm64-v8a`
5. Rebuild the app. In-app: System Information must show libqemu.so and libqemu_img.so as OK.

Alternative: build QEMU from https://github.com/qemu/qemu with the Android NDK yourself and place the
results under the same names (`libqemu.so`, `libqemu_img.so`, plus dependencies as lib*.so).
Check the QEMU and Termux licences (GPL) before distributing the APK.

## Guest files (you provide them)
- Kali ARM64 QEMU image or ARM64 installer ISO: https://www.kali.org/get-kali/
- aarch64 UEFI firmware (edk2 `QEMU_EFI.fd` / `edk2-aarch64-code.fd`) from the QEMU/edk2 packages.

## All ABIs (all devices)
The app now accepts arm64-v8a, armeabi-v7a, x86_64 and x86. Build QEMU once per ABI and run collect_qemu.py for each:
- arm64-v8a  : `-a aarch64` -> app/src/main/jniLibs/arm64-v8a
- armeabi-v7a: `-a arm`     -> app/src/main/jniLibs/armeabi-v7a
- x86_64     : `-a x86_64`  -> app/src/main/jniLibs/x86_64
- x86        : `-a i686`    -> app/src/main/jniLibs/x86
All of them still run qemu-system-aarch64 (the guest is always ARM64 Kali). An ABI without its libqemu.so installs fine, but the VM shows "libqemu.so not found".
