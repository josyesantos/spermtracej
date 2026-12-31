# SpermTraceJ · Methods and limitations

**Version 0.9.0 · English**

[User manual](User_Manual_EN.md) · [Português](Metodos_PT.md)

This document complements the user manual with information for scientific interpretation and reproducibility.

## Capabilities and limitations

Assisted proposals require a single 24-bit RGB image, valid calibration and a confirmed compatible profile. When dimensional limits are used, an initial area outside the expected range triggers the oval strategy’s dimension-guided second pass. Accepted measurements can still fall outside that range. Non-oval strategies do not use the oval second pass. Mean-guided mode needs at least one positive mean in the correct units pinned to the profile. This mode does not require minima or maxima.

| Strategy | Availability and evidence |
|---|---|
| Oval | Product strategy with the most experience in use. Demonstrations cover specific conditions. |
| Round and elongated non-filiform | Experimental strategies. Evaluate each context separately. |
| Curved, hooked, filiform, complex or undetermined | Manual tracing. The optional oval fallback requires explicit selection and remains experimental, with no specialized method for these shapes. |
| mean-v1 / mean-v2 | Historical revisions retain mean-v1 when pinned. mean-v2 combines boundary evidence and guidance from means, with additional refinement for the oval strategy where applicable. |
| contrast-v1 | Experimental shape and contrast mode. A compatible profile and scale are required. It can operate without a literature reference. |
| Auto Batch | Batch color adjustment. Whole-field detection and automatic measurement of all cells are outside this scope. |

Specific combinations have been demonstrated in eosin–nigrosin and Rose Bengal. Catalog entries and configuration do not establish performance across species, preparations, shapes or stains. In **Rose Bengal, weakly stained heads can yield incomplete outlines or no proposal**. Review each cell. Trace eligible targets manually when the proposal fails and record refusals, corrections and exclusions according to the protocol. A refusal does not represent an absent cell, a zero measurement or random sampling.

## Measurement and traceability

Area is the pixel count inside the rasterized ROI multiplied by squared scale. Perimeter is ImageJ’s ROI boundary length converted using the scale. Length uses a continuous internal chord from HeadChords, with the manual direction where recorded. Width uses the longest internal perpendicular chord, with its guide where recorded. A valid scale in µm/px gives area in µm² and lengths in µm. Pixel results are identified separately.

An invalid outline prevents measurement. An invalid or unavailable axis can leave length or width unavailable even when area and perimeter are available. Missing values remain blank. Review the outline and check valid denominators for each variable, exclusions and the descriptive unit. Cell counts do not establish the number of independent biological samples. Stored settings and per-image adjustments do not guarantee exact algorithmic replay of an old proposal. Preserve the accepted outline, originals and backups. Avoid resaving current files in older software versions.

## Demonstrations and publications

This release demonstrates manual and assisted tracing with human review. Quality depends on the image and context. Scientific validation for a particular combination and protocol requires dedicated evaluation. Tie claims, tutorials, figures and measurements to the exact frozen version and authorized protocol. Keep article images and reserved evaluation data separate from adjustment and training.

