package spermtracej.v088test;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Writes the batch XLSX workbook using native numeric cells and inline text. */
public class ExcelLote {
    private static final String CONTENT_TYPES =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>";

    private static final String ROOT_RELATIONSHIP =
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>";

    private static final String STYLES =
        "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
        "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"0.000\"/></numFmts>" +
        "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
        "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/><color rgb=\"FFFFFFFF\"/></font></fonts>" +
        "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill>" +
        "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF244B5A\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"4\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\"><alignment wrapText=\"1\" vertical=\"center\"/></xf>" +
        "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/><xf numFmtId=\"14\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/></cellXfs>" +
        "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>";

    static String xml(String value) {
        return value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "");
    }

    static String column(int column) {
        String result = "";
        do {
            result = (char) ('A' + column % 26) + result;
            column = column / 26 - 1;
        } while (column >= 0);
        return result;
    }

    private static void part(ZipOutputStream zip, String name, String text) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes("UTF-8"));
        zip.closeEntry();
    }

    static void writeBatch(File folder, List<Object[]> cells, List<Object[]> images, boolean english) throws Exception {
        List<Object[]> calibrated = new ArrayList<>();
        List<Object[]> pixels = new ArrayList<>();
        calibrated.add(cellHeader(english, "µm"));
        pixels.add(cellHeader(english, "px"));

        for (Object[] row : cells) {
            if (english) {
                for (int column : new int[]{7, 8, 9, 14}) {
                    row[column] = englishValue(row[column]);
                }
            }
            (row[6] == null ? pixels : calibrated).add(row);
        }

        if (english) translateImageSheet(images);
        List<List<Object[]>> sheets = new ArrayList<>();
        List<String> names = new ArrayList<>();
        String cellName = english ? "Cells" : "Celulas";
        if (calibrated.size() > 1 || pixels.size() == 1) {
            names.add(cellName);
            sheets.add(calibrated);
        }
        if (pixels.size() > 1) {
            names.add(cellName + " (px)");
            sheets.add(pixels);
        }
        names.add(english ? "Images" : "Imagens");
        sheets.add(images);

        String filename = english ? "batch_measurements.xlsx" : "medidas_lote.xlsx";
        write(new File(folder, filename), names.toArray(new String[0]), sheets);
    }

    private static void translateImageSheet(List<Object[]> images) {
        images.set(0, new String[]{
            "Filename", "Order", "Review status", "Accepted cells", "Pending cells",
            "Discarded cells", "Width (px)", "Height (px)", "µm per pixel",
            "Calibration confirmed", "Folder", "Species", "Stain", "Detection profile ID", "Profile status", "Profile version", "Calibration origin", "Calibration diagnostic"
        });
        for (int i = 1; i < images.size(); i++) {
            Object[] row = images.get(i);
            row[2] = englishValue(row[2]);
            row[9] = englishValue(row[9]);
        }
    }

    private static Object[] cellHeader(boolean english, String unit) {
        String length = " (" + unit + ")";
        return new String[]{
            english ? "Filename" : "Arquivo",
            english ? "Head ID" : "Cabeca",
            (english ? "Area" : "Área") + " (" + unit + "²)",
            (english ? "Perimeter" : "Perímetro") + length,
            (english ? "Length" : "Comprimento") + length,
            (english ? "Width" : "Largura") + length,
            english ? "µm per pixel" : "um_por_pixel",
            english ? "Calibration confirmed" : "Calibracao_confirmada",
            english ? "Outline method" : "Metodo_contorno",
            english ? "Dimension method" : "Metodo_dimensoes",
            "Major" + length, "Minor" + length, "Feret" + length, "MinFeret" + length,
            "Status", "ImageJ", english ? "Folder" : "Pasta",
            english ? "Centroid X (px)" : "Centroide X (px)",
            english ? "Centroid Y (px)" : "Centroide Y (px)",
            english ? "Species" : "Especie", english ? "Stain" : "Coloração",
            english ? "Detection profile ID" : "ID do perfil", english ? "Profile status" : "Status do perfil", english ? "Profile version" : "Versão do perfil"
        };
    }

    private static Object englishValue(Object value) {
        switch (value.toString()) {
            case "SIM": return "Yes";
            case "NAO": return "No";
            case "ACEITO": return "Accepted";
            case "NAO_ABERTA": return "Not opened";
            case "FORMATO_NAO_SUPORTADO": return "Unsupported format";
            case "COM_PENDENCIAS": return "Pending review";
            case "REVISADA": return "Reviewed";
            case "EM_REVISAO": return "Under review";
            case "borda_morfometria_v2": return "Edge detection with soft size reference (v2)";
            case "borda_morfometria_v3_fundo_local": return "Edge detection with sector-based local background (v3)";
            case "borda_morfometria_v3_fundo_local_ajuste_cor": return "Edge detection with sector-based local background and color adjustment (v3)";
            case "maior_corda_interna_e_largura_maxima_perpendicular": return "Longest internal chord and maximum perpendicular width";
            case "maior_corda_na_direcao_manual_e_largura_maxima_perpendicular": return "Longest chord in manual direction and maximum perpendicular width";
            case "clique_java_v1": return "Click-assisted segmentation (v1)";
            case "corrigido_manualmente": return "Manually corrected";
            case "maior_distancia_e_corda_perpendicular": return "Maximum distance and perpendicular chord";
            case "eixo_manual_largura_manual": return "Manual length and manual width";
            case "eixo_automatico_largura_manual": return "Automatic length and manual width";
            case "eixo_manual_e_corda_perpendicular": return "Manual axis and perpendicular chord";
            case "um": return "µm";
            case "um2": return "µm²";
            case "pixel2": return "pixel²";
            default: return value;
        }
    }

    public static void write(File file, String[] names, List<List<Object[]>> sheets) throws Exception {
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
            writePackageMetadata(zip, names);
            part(zip, "xl/styles.xml", STYLES);
            for (int i = 0; i < sheets.size(); i++) {
                part(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", worksheet(sheets.get(i)));
            }
        }
    }

    private static void writePackageMetadata(ZipOutputStream zip, String[] names) throws Exception {
        StringBuilder contentTypes = new StringBuilder(CONTENT_TYPES);
        StringBuilder workbook = new StringBuilder(
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
        StringBuilder relationships = new StringBuilder(
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");

        for (int i = 0; i < names.length; i++) {
            int id = i + 1;
            contentTypes.append("<Override PartName=\"/xl/worksheets/sheet")
                .append(id).append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
            workbook.append("<sheet name=\"").append(xml(names[i])).append("\" sheetId=\"")
                .append(id).append("\" r:id=\"rId").append(id).append("\"/>");
            relationships.append("<Relationship Id=\"rId").append(id)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                .append(id).append(".xml\"/>");
        }

        relationships.append("<Relationship Id=\"rId").append(names.length + 1)
            .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
        part(zip, "[Content_Types].xml", contentTypes.append("</Types>").toString());
        part(zip, "_rels/.rels", ROOT_RELATIONSHIP);
        part(zip, "xl/workbook.xml", workbook.append("</sheets></workbook>").toString());
        part(zip, "xl/_rels/workbook.xml.rels", relationships.toString());
    }

    private static String worksheet(List<Object[]> rows) {
        int columns = rows.get(0).length;
        StringBuilder sheet = new StringBuilder(
            "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><dimension ref=\"A1:")
            .append(column(columns - 1)).append(rows.size())
            .append("\"/><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");

        appendColumns(sheet, rows.get(0));
        sheet.append("</cols><sheetData>");
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            appendRow(sheet, rows.get(rowIndex), rowIndex, columns);
        }
        return sheet.append("</sheetData><autoFilter ref=\"A1:")
            .append(column(columns - 1)).append(rows.size()).append("\"/></worksheet>").toString();
    }

    private static void appendColumns(StringBuilder sheet, Object[] header) {
        for (int column = 0; column < header.length; column++) {
            String heading = String.valueOf(header[column]);
            int width = Math.max(14, Math.min(36, heading.length() + 3));
            if (column == 0 || heading.equals("Pasta") || heading.equals("Folder")) width = 30;
            sheet.append("<col min=\"").append(column + 1).append("\" max=\"")
                .append(column + 1).append("\" width=\"").append(width).append("\" customWidth=\"1\"/>");
        }
    }

    private static void appendRow(StringBuilder sheet, Object[] row, int rowIndex, int columns) {
        sheet.append("<row r=\"").append(rowIndex + 1).append("\"")
            .append(rowIndex == 0 ? " ht=\"32\" customHeight=\"1\"" : "").append(">");
        for (int column = 0; column < columns; column++) {
            Object value = row[column];
            if (value == null) continue;
            appendCell(sheet, value, rowIndex, column);
        }
        sheet.append("</row>");
    }

    private static void appendCell(StringBuilder sheet, Object value, int rowIndex, int column) {
        String reference = column(column) + (rowIndex + 1);
        if(value instanceof java.time.LocalDate){
            long serial=java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.of(1899,12,30),(java.time.LocalDate)value);
            sheet.append("<c r=\"").append(reference).append("\" s=\"3\"><v>").append(serial).append("</v></c>");return;
        }
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            if (!Double.isNaN(number) && !Double.isInfinite(number)) {
                int style = value instanceof Integer || value instanceof Long ? 0 : 2;
                sheet.append("<c r=\"").append(reference).append("\" s=\"").append(style)
                    .append("\"><v>").append(number).append("</v></c>");
            }
            return;
        }
        sheet.append("<c r=\"").append(reference).append("\" s=\"")
            .append(rowIndex == 0 ? 1 : 0)
            .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
            .append(xml(String.valueOf(value))).append("</t></is></c>");
    }
}
