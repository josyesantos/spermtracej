# SpermTraceJ 0.9.0

An ImageJ/Fiji plugin for tracing and reviewing sperm heads, measuring area, perimeter, length and width, and bringing records together in Morphometric Reports. Conceived by Josye Bianca Santos and developed with assistance from ChatGPT.

## Getting started

1. Close Fiji and retain the installation, previous JARs, the local catalog and your projects. In a Fiji copy, place only **SpermTraceJ_0.9.0.jar** in the **plugins** folder under that filename.
2. Start Fiji and choose **Plugins > SpermTraceJ**. This command opens the console. Check the version under **Info**.
3. Open a copy of an image or project. Confirm its scale and experimental conditions. Choose **Draw head** to trace directly. Before using **New head**, check the settings for assisted proposals. Review and accept each outline you want to measure.

See the [English manual](docs/Manual_EN.md) for setup, calibration, review, compatibility and export. The [Portuguese manual](docs/Manual_PT.md) uses Portuguese interface labels.

## Technical documentation

- [Build the JAR](BUILDING.md)
- [Changes in this version](CHANGELOG.md)
- [Third-party credits](THIRD_PARTY_NOTICES.md)
- [Project credits and assistance](AI_DISCLOSURE.md)
- [Citation](CITATION.cff)

Assisted outlines require operator review and the current scope is a functional demonstration.

In Rose Bengal, weakly stained heads can produce incomplete outlines or no proposal. Review each proposal and trace manually when needed. Use a nominally frozen version for article figures and measurements under the authorized protocol.

## License and corresponding source

GPL-3.0-only applies to eligible materials as described in the [scope map](LICENSES_SCOPE.md) and the [official text](LICENSE). See the third-party notices for components with their own terms. Obtain corresponding source alongside the JAR through the same project channel. Citation is recommended and voluntary. The software comes without warranty as provided by the license.
