# Emulator boot timeout fix

Release APK #528: build-apk passed, all 3 emulators (API 28/35/36) timed out
waiting to boot. Classic cause on GitHub runners: KVM not enabled.

Workflow change needed in `.github/workflows/release-apk.yml`, in the
`emulator-visual-review` job, before the android-emulator-runner step:

```yaml
      - name: Enable KVM
        run: |
          echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
          sudo udevadm control --reload-rules
          sudo udevadm trigger --name-match=kvm
```

And on the emulator-runner step add:

```yaml
          emulator-options: -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -camera-back none
          disable-animations: true
```

This file exists because the Muse GitHub App cannot write workflow files
(403 Resource not accessible by integration), even with Solo's approval.
Solo can paste the two blocks above, or grant the app Workflows permission.
Consider dropping to API 35 only to save time.
