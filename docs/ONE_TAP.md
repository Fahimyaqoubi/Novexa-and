# One-tap setup (NOVEXA KALI)

User flow: open app -> tap **Start Kali** -> the app creates the VM, downloads the disk, boots, opens the console.

This needs a ready-made ARM64 Kali disk that **you prepare once and host over HTTPS**
(the official site does not give me a verified ARM64 QEMU qcow2 link, so none is hard-coded).

## 1. Prepare the image once (inside a working Kali ARM64 VM)
1. Serial console + automatic root login (what the app terminal uses):
   ```
   sudo mkdir -p /etc/systemd/system/serial-getty@ttyAMA0.service.d
   printf '[Service]\nExecStart=\nExecStart=-/sbin/agetty --autologin root --noclear %%I $TERM\n' | sudo tee /etc/systemd/system/serial-getty@ttyAMA0.service.d/autologin.conf
   sudo systemctl enable serial-getty@ttyAMA0
   ```
2. DNS (QEMU's built-in resolver does not work on Android):
   `printf '[main]\ndns=none\n' | sudo tee /etc/NetworkManager/conf.d/dns.conf` then
   `echo 'nameserver 1.1.1.1' | sudo tee /etc/resolv.conf`. Verify `apt update` works.
3. Optional: change the default kali/kali password, `sudo apt clean`, `sudo fstrim -a`, power off.
4. Shrink: `qemu-img convert -c -O qcow2 in.qcow2 kali.qcow2` then `gzip -9 kali.qcow2` (supported: plain image or `.gz`).
5. `sha256sum kali.qcow2.gz`

## 2. Configure the app
Edit `app/src/main/assets/setup.json`:
```
{"imageUrl":"https://YOUR-HOST/kali.qcow2.gz","imageSha256":"<64 hex>",
 "firmwareUrl":"https://YOUR-HOST/QEMU_EFI.fd","firmwareSha256":"<64 hex>"}
```
Or drop the UEFI file into `app/src/main/assets/firmware.fd` (then no firmware URL is needed).
SHA-256 is mandatory; HTTPS only; interrupted downloads resume.
Also place `libqemu.so` / `libqemu_img.so` as in `docs/BUILD_QEMU.md`.
