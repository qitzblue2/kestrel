# Code signing policy

Kestrel Launcher's Windows installers are code-signed so that Windows and its
users can confirm the files are genuine and unchanged.

Free code signing is provided by [SignPath.io](https://signpath.io), with a
certificate issued by the [SignPath Foundation](https://signpath.org).

## How signing works

- Installers are built only by the automated **Build Windows installer** GitHub
  Actions workflow in this repository, directly from the source checked in here.
- The built installer is submitted to SignPath, which signs it. Maintainers
  never hold the signing certificate or its key.
- Only builds of the `main` branch are signed and released.

## Privacy

Kestrel Launcher does not collect or send usage data. See the privacy policy at
<https://kestrelmc.org/privacy> for what the app connects to.
