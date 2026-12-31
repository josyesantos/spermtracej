# SpermTraceJ · User manual

**Version 0.9.0 · English**  
Conceived by Josye Bianca Santos. Developed with assistance from ChatGPT.

## 1. Install and open

With Fiji closed, copy **SpermTraceJ_0.9.0.jar** to **plugins** in a test installation. Keep only one SpermTraceJ JAR in that folder. Retain the filename, including the underscore. ImageJ needs it to recognize the menu command. Choose **Plugins > SpermTraceJ**. The **Project** drawer opens expanded. Check the version under **Info**. Use the control at the bottom to switch between English and Portuguese.

To return to the previous version, close Fiji and restore the previous JAR. Keep files from different versions separately. Use project copies for testing and when reopening in an older version.

Runtime checks used OpenJDK 21 and ImageJ 1.54q99. The build checks the Java 8 API. Execution on Java 8 has not been tested.

## 2. Open an image or project and confirm scale

Use **Open folder** to add images, **Open image** for individual files or **Open project** for a **.morfproj** file. Hover over icons to read their tooltips. Use the navigation controls to check the image and the head under review.

Before interpreting results in physical units, check the scale in **µm/px**. With **Calibrate bar**, click the two ends of the same scale bar and enter its length and unit. If sharing calibration across a batch, confirm which images it applies to. For a separately calibrated image, confirm its individual exception and retain inheritance for the remaining images. Resolve missing or conflicting scale before assisted detection. Measurements in pixels and in physical units use different units. Preserve that distinction when interpreting and exporting results.

## 3. Set experimental conditions

Open **Project species and stain** in the Project drawer and select the entries that correspond to the images. Set stage and treatment independently. For an image, choose inheritance, explicit absence or an image-specific value as appropriate. **Apply to project** confirms the selection. Save the **.morfproj** file to keep the settings. Entries created in the local catalog are retained if you cancel the dialog.

A clean installation offers catalog choices and starts with no species, stain or profile selected. The scientific reference library starts empty. Manual tracing is available without creating or importing a reference.

## 4. Choose an outline method

| Mode | Input and setup | Scope |
|---|---|---|
| **Draw head** | Operator-traced outline. Confirm scale for area in µm² and other measurements in µm. | Available when assisted detection is blocked or does not delineate a head adequately. |
| **With dimensional limits** | Confirmed scale, compatible profile and eight valid limits. These cover minimum/maximum area, length and width and the two post-cooling minima. | The limits guide the proposal. They can be entered from documented criteria. A literature reference is optional. |
| **Mean-guided** | Confirmed scale, compatible profile and a pinned reference with positive means in the correct units. Check species and stain. Cross-stain use requires justification and confirmation where applicable. | Means guide the choice among local candidates. The mode does not use standard deviations or turn means into bounds. A reference linked for consultation alone does not enable proposals. Older revisions can pin mean-v1. Newly selected mean-guided revisions use mean-v2. |
| **Shape and contrast (experimental)** | Confirmed scale and a compatible experimental profile. The mode can run without a literature reference. | Available for exploration, with operator review. Performance can vary with stain, shape and boundary evidence. |

In **Create configuration** or **Review profile**, select the project combination and review shape and relevant settings. Choose **Save configuration**, then **Use this profile in project**. Save the project to retain the selected revision. An incomplete revision can be kept for manual work. **Next step** indicates why a proposal is unavailable. Adding a species, morphotype or stain expands the catalog and requires its own evaluation for scientific use.

## 5. Review, correct and accept

With **New head**, click the center of the head when assisted detection is available. Zoom in and check that the outline corresponds to the intended head. Inspect weak boundaries and nearby flagella or cells. Edit, accept or discard. A pending review is restored when you return to the image.

With **Draw head**, trace the boundary and release to close it. If the draft does not form a valid outline, keep editing. Drag vertices to adjust. Use **Shift + drag** to continue, **Backspace** to step back, **Enter** to check and **Esc** to deliberately cancel. While drawing, use **Cancel drawing** (or **Esc**) to return to selection in the image. **Restart drawing** clears only the draft and starts another. **Check drawing** rechecks the draft. Once you have a valid outline, choose **Accept edit**. An invalid outline or axis leaves the affected measurement unavailable. Review the outline and axes before accepting.

## Capabilities and limitations (DOC-01 and DOC-02)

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

## Measurement and traceability (DOC-03)

Area is the pixel count inside the rasterized ROI multiplied by squared scale. Perimeter is ImageJ’s ROI boundary length converted using the scale. Length uses a continuous internal chord from HeadChords, with the manual direction where recorded. Width uses the longest internal perpendicular chord, with its guide where recorded. A valid scale in µm/px gives area in µm² and lengths in µm. Pixel results are identified separately.

An invalid outline prevents measurement. An invalid or unavailable axis can leave length or width unavailable even when area and perimeter are available. Missing values remain blank. Review the outline and check valid denominators for each variable, exclusions and the descriptive unit. Cell counts do not establish the number of independent biological samples. Stored settings and per-image adjustments do not guarantee exact algorithmic replay of an old proposal. Preserve the accepted outline, originals and backups. Avoid resaving current files in older software versions.

## Demonstrations and publications (DOC-04)

This release demonstrates manual and assisted tracing with human review. Quality depends on the image and context. Scientific validation for a particular combination and protocol requires dedicated evaluation. Tie claims, tutorials, figures and measurements to the exact frozen version and authorized protocol. Keep article images and reserved evaluation data separate from adjustment and training.

## 6. Reports and export

1. In **Morphometric Reports > Collection**, choose **Add projects** and select the **.morfproj** files. Check images, inclusion of accepted cells, calibration and effective metadata. **Apply** updates the collection in memory and **Save** writes the **.morfcol** file.
2. Under **Analysis**, set filters, groupings and the descriptive unit (cell, image, ejaculate or animal). Check counts at each level and resolve any issues before generating a report.
3. On the **Report** tab, review descriptive statistics, representative cells and 2D trends as available for the collection. Use **Export** and check the file, units, included records and data provenance. Reports describe the records analyzed. The study protocol defines experimental units and statistical inference.

Exports may include project and image paths and experimental metadata. Review them and the relevant permissions before sharing a copy.

## 7. Compatibility and support

Use **Save as** with a new filename to upgrade older projects and collections. Older versions can lose treatment, individual scale exceptions or extensions when resaving newer files. Keep originals and backups. If the software reports an unsupported structure, retain the file and identify the version that wrote it.

See **Info** for the project contact. When reporting an issue, include the SpermTraceJ, Fiji/ImageJ and Java versions, the operating system and the steps you followed. Use a synthetic example where possible. Share research images, profiles and projects only with permission.
See the [license scope map](../LICENSES_SCOPE.md) and the [official terms](../LICENSE).
