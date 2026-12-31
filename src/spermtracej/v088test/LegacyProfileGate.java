package spermtracej.v088test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Read-only recognition of a pre-existing private experimental profile.
 * The historical ID is the only retained legacy identifier, needed to prevent
 * replacement by generic parameters. No importer, fingerprint, or parameter
 * values are included in the distributable candidate.
 * New automatic proposals using this identity remain disabled pending review.
 */
final class LegacyProfileGate {
    private LegacyProfileGate() { }
    static final String HISTORICAL_ID="rb01.sapajus-apella.rosa-bengala.v2";
    static boolean matches(String identity) { return HISTORICAL_ID.equals(identity); }
    static boolean matches(DetectionProfiles.Profile p) { return p!=null && matches(p.id); }

    /** Fail closed on missing, malformed, duplicated, unknown or incomplete snapshots. */
    static boolean completeSnapshot(String snapshot) {
        if(snapshot==null || snapshot.trim().isEmpty())return false;
        try {
            byte[] bytes=Base64.getDecoder().decode(snapshot);
            if(bytes.length==0 || bytes.length>64*1024)return false;
            // Properties.store writes simple parameter names on separate lines.
            // Reject ambiguous duplicate keys instead of accepting the last value.
            String text=new String(bytes,StandardCharsets.ISO_8859_1);
            Set<String> lines=new HashSet<>();
            for(String row:text.split("\\r?\\n")) {
                String item=row.trim();
                if(item.isEmpty() || item.startsWith("#") || item.startsWith("!"))continue;
                int delimiter=item.indexOf('=');
                if(delimiter<=0 || item.indexOf('\\')>=0)return false;
                String key=item.substring(0,delimiter).trim();
                if(!lines.add(key))return false;
            }
            Properties properties=new Properties();
            properties.load(new ByteArrayInputStream(bytes));
            Set<String> expected=new LinkedHashSet<>(DetectionProfiles.Parameters.defaultValues().keySet());
            expected.addAll(Arrays.asList(DetectionProfiles.DIMENSIONS));
            if(!properties.stringPropertyNames().equals(expected) || !lines.equals(expected))return false;
            java.util.LinkedHashMap<String,Double> values=new java.util.LinkedHashMap<>();
            for(String key:expected) {
                double value=Double.parseDouble(properties.getProperty(key));
                if(!Double.isFinite(value))return false;
                values.put(key,value);
            }
            return DetectionProfiles.completeDimensions(values);
        } catch(Exception malformed) { return false; }
    }

    static String notice(String snapshot) {
        if(!completeSnapshot(snapshot))return PortableProjects.t(
            "Perfil histórico: snapshot ausente, incompleto ou ambíguo. Novas propostas automáticas bloqueadas; registros e exportação preservados.",
            "Historical profile: missing, incomplete or ambiguous snapshot. New automatic proposals blocked; existing records and export preserved.");
        return PortableProjects.t(
            "Perfil histórico somente para leitura. Novas propostas automáticas bloqueadas até verificação de equivalência e autorização específica.",
            "Historical profile is read-only. New automatic proposals are blocked pending equivalence checks and explicit authorization.");
    }
}
