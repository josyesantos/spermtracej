# SpermTraceJ · User manual

**Version 0.9.0 · English**  
Conceived by Josye Bianca Santos. Developed with assistance from ChatGPT.

[Português](User_Manual_PT.md) · [Home](../README.md) · [Methods and limitations](Methods_EN.md)

## Contents

1. [Installation and requirements](#1-installation-and-requirements)
2. [Interface, images and calibration](#2-interface-images-and-calibration)
3. [Your first manual measurement](#3-your-first-manual-measurement)
4. [Species, stains and projects](#4-species-stains-and-projects)
5. [Assisted detection](#5-assisted-detection)
6. [Review and editing](#6-review-and-editing)
7. [Morphometric Reports](#7-morphometric-reports)
8. [Export and data preservation](#8-export-and-data-preservation)
9. [Limitations and scientific methods](#9-limitations-and-scientific-methods)
10. [Frequently asked questions](#10-frequently-asked-questions)
11. [Support](#11-support)

## 1. Installation and requirements

ImageJ/Fiji must be installed ([Fiji](https://fiji.sc/)). Runtime checks used OpenJDK 21 and ImageJ 1.54q99. The build checks the Java 8 API, but execution on Java 8 has not been tested.

1. Download **SpermTraceJ_0.9.0.jar** from the [releases page](https://github.com/josyesantos/spermtracej/releases).
2. Close Fiji.
3. Copy the JAR to the Fiji `plugins` folder. Keep **only one SpermTraceJ JAR** in this folder.
4. Restart Fiji and choose **Plugins > SpermTraceJ**.
5. Check the version under **Info**. Use the control at the bottom to change the language.

Do not rename the JAR: the underscore is required for ImageJ to recognize the menu command. Keep previous versions separately.

## 2. Interface, images and calibration

The window opens with the **Project** section expanded. Hover over icons to read their tooltips. Project, Image and Measurements contain the main tools.

![Project and Image controls](figures/project-tools.png)

*Project and Image controls.*

### Open images

- **Open image**: select individual files.
- **Open folder**: add images from a folder.
- **Open project**: reopen a `.morfproj` file.

Use the zoom and navigation controls to locate the head. **Batch** displays image thumbnails. **Center on head** centers the selected cell.

### Calibrate the image

Confirm the pixel size (µm/px) before interpreting physical measurements or using assisted detection.

**Using a scale bar**

1. Under Measurements, select **Calibrate bar**.
2. Click the two ends of the same scale bar.
3. Enter its length and unit.
4. Confirm the calibration and its scope (image or batch).

**Using a known pixel size**

1. Select **Set pixel size manually**.
2. Enter your image scale in µm/px. Use a period as the decimal separator, even in the Portuguese interface: for example, `0.10` rather than `0,10`. Use the value for your own image.
3. Confirm the calibration scope.

![Calibration confirmation dialog](figures/calibration-confirmation.png)

*Synthetic example: apply to the image or review batch scope. The displayed value is not a recommendation.*

Enable **Shared batch scale** only when the images have the same magnification and resolution and share the scale. For an image with its own scale, confirm an individual exception without changing the other images' scales. Resolve missing or conflicting scales before assisted detection. Do not mix pixel-based results with physical measurements.

## 3. Your first manual measurement

You do not need scientific references or a detection configuration to start measuring manually.

![Measurement controls](figures/measurement-tools.png)

*New head, Draw head, Outline, Length, Width and Accept edit.*

1. Open and calibrate an image as described above.
2. Zoom in on a head that can be traced according to your protocol.
3. Under **Measurements**, select **Draw head**.
4. Trace the head boundary and release to close the outline.
5. Check the outline and axes; adjust them if necessary (see [Review and editing](#6-review-and-editing)).
6. Once the outline is valid and reviewed, select **Accept edit**.
7. Under Project, use **Save project (Ctrl+S)** to save your work in a `.morfproj` file.
8. To obtain the workbook, use **Export Excel** and choose where to save it (see [Export](#8-export-and-data-preservation)).

With valid calibration, area is expressed in µm² and perimeter, length and width in µm. Measurements derive from the accepted outline. Missing values are not zeros.

## 4. Species, stains and projects

Under **Project > Project species and stain**, select the species and stain corresponding to the images. Set stage and treatment separately.

- Use inherited project values when they apply to the image.
- Set an individual exception when an image has its own condition.
- Explicitly indicate absence when the information does not apply or is unavailable, as appropriate.

Select **Apply to project** and save the `.morfproj` file. Entries created in the local catalog are retained even if you cancel the dialog.

A clean installation starts with no species, stain or profile selected; the scientific reference library is empty. Adding species, morphotypes and stains expands configuration options but does not establish scientific performance under those conditions.

## 5. Assisted detection

**New head** proposes an outline for a head selected by clicking. It requires a single 24-bit RGB image, valid calibration and a confirmed compatible detection profile. It does not automatically measure the entire field.

### Choose a strategy

| Strategy | Requirements | When to consider it |
|---|---|---|
| With dimensional limits | Eight valid limits: area, length and width (minima and maxima), plus the two post-cooling minima. | When documented dimensional criteria are available. A literature reference is optional. |
| Mean-guided | At least one positive mean in the correct unit, pinned in a profile reference. | When means relevant to the species and stain are available. No minima/maxima or standard deviations are used. |
| Shape and contrast (experimental) | A compatible experimental profile. | Exploration when no suitable reference is available; depends on shape and image quality. |

All strategies require outline review. Check species and stain; cross-stain use of means requires justification and confirmation where applicable. A reference linked only for consultation does not enable assisted proposals.

### Configure and use a profile

1. In **Create configuration** or **Review profile**, check the project combination.
2. Select the morphotype and strategy; enter relevant parameters.
3. Select **Save configuration**, then **Use this profile in project**.
4. Save the project to retain the selected revision.
5. If detection is blocked, check **Next step**. An incomplete profile can be kept for manual work.

![Detection profile configuration](figures/detection-settings.png)

*Synthetic experimental profile without a scientific reference. The displayed choices and values are not species-specific recommendations.*

### Measure with an assisted proposal

1. Select **New head**.
2. Click the center of the head of interest.
3. Zoom in and check whether the proposal follows the actual boundary.
4. Correct, accept or discard the outline. If no suitable proposal is available, use **Draw head**.

The oval strategy has the most experience in use. Round and elongated non-filiform strategies are experimental. Other morphotypes require manual tracing or explicit selection of the experimental oval fallback, which is not specialized for these shapes. See [Methods and limitations](Methods_EN.md) for strategy and algorithm revision details.

## 6. Review and editing

- **Outline**: adjust vertices according to the head boundary.
- **Length** and **Width**: adjust the axis guides if necessary.
- **Show lines**, cell visibility and **Cell review**: assist inspection.
- **Accept edit**: confirm the reviewed result.
- **Discard head**: discard the selection when appropriate to your protocol.

Zoom in and inspect weak boundaries, nearby flagella and neighboring cells. A pending review is restored when you return to the image.

### If a manual outline does not close correctly

Keep the draft in editing mode and drag vertices to correct it.

| Action | Command |
|---|---|
| Continue tracing | Shift + drag |
| Step back | Backspace |
| Check the draft | Enter or Check drawing |
| Start again | Restart drawing (clears only the draft) |
| Cancel and return to selection | Esc or Cancel drawing |

An invalid outline prevents measurement; an invalid axis can leave only the affected measurement unavailable. Check before accepting.

### View adjustments

Under **Color**, use the available adjustments to improve visualization when necessary. **Auto** adjusts the current image's color; **Auto Batch** adjusts each image in the batch. Neither detects heads. Compare with **Original** and preserve the original micrographs. Assisted proposals may use the color-adjusted copy.

## 7. Morphometric Reports

Under Project, open **Morphometric reports**. The module combines projects and organizes results in three stages.

![Morphometric Reports tabs](figures/reports-navigation.png)

### Collection: select data

1. Choose **Add projects** and select the `.morfproj` files.
2. Check images, accepted/included cells, calibration and effective metadata.
3. Adjust inclusion or exclusion according to your protocol.
4. Select **Apply** to update changes in memory and **Save** to write the collection to a `.morfcol` file.

![Collection project tools](figures/collection-tools.png)

*Hover over icons to identify their actions.*

### Analysis: organize results

1. Choose groupings (for example, treatment and stage), filters and the descriptive unit: cell, image, ejaculate or animal.
2. Check counts at each level and resolve pending issues.
3. Select **Generate report**. Generate it again if you change the criteria.

![Analysis configuration](figures/analysis-settings.png)

*Example grouping by treatment and stage, with cell as the descriptive unit. Choose criteria for your study.*

### Report: review results

Consult **Statistics** and **Representative cells** (actual cells traceable to their source images). Under **2D trends**, view outline overlays and spatial occupancy for eligible records. These descriptive views do not represent a validated mean shape.

![Report views](figures/report-views.png)

Reports are descriptive. The study protocol must define the experimental unit and statistical inference; the number of cells is not the number of independent samples.

## 8. Export and data preservation

- Under Project, **Export Excel** exports batch measurements as an `.xlsx` workbook and creates an output folder with ROIs. Choose the destination and retain the associated files.
- In Report, **Export** provides the available options for collection results.
- Check the generated file: units, valid counts per variable, inclusion, exclusion, metadata and provenance.
- Keep `.morfproj` and `.morfcol` files, original images and backups separately.

Exports may contain project and image paths and experimental metadata. Review the data and permissions before sharing.

When upgrading older projects or collections, use **Save as** with a different name. Older versions may lose treatment, calibration exceptions and extensions when resaving newer files. If you encounter an unsupported structure, retain the file and identify the version that wrote it. To return to an earlier plugin version, close Fiji and restore the saved JAR; prefer project copies.

## 9. Limitations and scientific methods

SpermTraceJ 0.9.0 is a functional demonstration, not a biological validation. Detection depends on stain, shape, contrast, boundary evidence and calibration. In **Rose Bengal**, weakly stained heads can yield incomplete outlines or no proposal. Review each cell and use manual tracing when needed. Record refusals, corrections and exclusions according to the protocol. A refusal does not imply an absent cell, a zero measurement or random sampling.

Measurements derive from the accepted outline, not reference values. See [Methods and limitations](Methods_EN.md) for geometric definitions, strategy details, traceability and research use.

## 10. Frequently asked questions

| Question | What to do |
|---|---|
| The plugin does not appear under Plugins. | Check the `plugins` folder and original JAR filename, then restart Fiji. |
| I cannot enter the pixel size. | Check the decimal separator and unit as explained in [calibration](#2-interface-images-and-calibration). |
| Do I need a literature reference? | Not for manual tracing. It depends on the assisted strategy. |
| New head is unavailable. | Check 24-bit RGB, scale and profile. Read Next step. |
| The proposed outline is incorrect. | Edit or discard it; use Draw head if needed. |
| Does Auto Batch measure every cell? | No. It adjusts the color of each image in the batch. |
| Can I work with other species? | Yes, with appropriate configuration and dedicated scientific evaluation; a catalog entry does not guarantee performance. |
| Can I combine projects? | Yes. Use Collection in Morphometric Reports. |
| Why is a measurement blank? | Check validity of the outline and relevant axis. Missing is not zero. |

## 11. Support

Contact: [spermtracej@gmail.com](mailto:spermtracej@gmail.com), also available under **Info**.

When reporting an issue, include SpermTraceJ, Fiji/ImageJ and Java versions, operating system, steps followed and displayed message. Use a synthetic example whenever possible; share research files only with permission.

[License scope](../LICENSES_SCOPE.md) · [License](../LICENSE) · [Privacy and contribution](Privacidade_Contribuicao_PT_EN.md)

*Illustrated GitHub reference edition. Cropped screenshots show nominal 0.9.0 controls in English; calibration and profile examples are synthetic. The original manuals are included in the release documentation package.*
