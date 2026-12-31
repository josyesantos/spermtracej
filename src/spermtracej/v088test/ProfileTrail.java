package spermtracej.v088test;

import java.util.*;
import java.io.*;
import java.time.Instant;
import static spermtracej.v088test.PortableProjects.t;
import spermtracej.v088test.DetectionProfiles.Profile;
import spermtracej.v088test.ReferenceStore.Revision;

/** One atomic commit with the profile catalog. Never used to derive detector values. */
final class ProfileTrail {
    final Map<String,Properties> events=new LinkedHashMap<>();
    String problem="";
    static String hash(Properties p){
        try{return ReferenceStore.checksum(p);}catch(IOException e){throw new IllegalStateException(e);}
    }
    static String digest(DetectionProfiles repo,Profile p){
        Properties state=new Properties();
        if(!p.guidance.isEmpty())state.setProperty(Guidance.KEY,p.guidance);
        if(!p.morphology.isEmpty())state.setProperty("head.morphology",p.morphology);
        state.setProperty("id",p.id);state.setProperty("version",""+p.version);
        state.setProperty("species",p.species);state.setProperty("stain",p.stain);
        state.setProperty("sp",p.speciesProfileId);state.setProperty("st",p.stainProfileId);
        p.values.forEach((k,v)->state.setProperty("own."+k,v.toString()));
        repo.effective(p).v.forEach((k,v)->state.setProperty("effective."+k,v.toString()));
        return hash(state);
    }
    static void require(boolean ok,String pt,String en){
        if(!ok)throw new IllegalArgumentException(t(pt,en));
    }
    static String source(Properties p){
        for(String k:new String[]{"doi","citation","origin","title"}){
            String s=p.getProperty(k,"").trim();if(!s.isEmpty())return s;
        }
        return "";
    }
    // Fold only to identify absence labels. Never derive a real stain ID from folded text.
    private static final Set<String> ABSENT=new HashSet<>(Arrays.asList(
        "","unknown","desconhecida","desconhecido","na","n-a","none","indeterminada",
        "indeterminado","not-specified","nao-informada","nao-informado"));
    static boolean unknownStain(String raw){
        if(raw==null)return true;
        String folded=CatalogLabels.fold(raw.replace('\u00a0',' ').replace('\u202f',' '));
        return ABSENT.contains(SpeciesSettings.id(folded));
    }
    static String stain(String n){
        return unknownStain(n)?"":SpeciesSettings.id(CatalogLabels.stainKey(n,null));
    }

    // Match whole Web addresses before examining the remaining text for local paths.
    // Only parsing is performed. URLs are never requested or rewritten in the record.
    private static final java.util.regex.Pattern WEB=java.util.regex.Pattern.compile(
        "(?i)\\bhttps?://[^\\s<>\"\\\\]+");
    private static final java.util.regex.Pattern LOCAL=java.util.regex.Pattern.compile(
        "(?i)\\bfile:|(?<![a-z0-9])[a-z]:[\\\\/]|\\\\\\\\|/(?:home|users)/|(?:^|[\\s(=,;:\"'])~?/(?!/\\s)[^\\s]");
    static boolean localPath(String text){
        java.util.regex.Matcher web=WEB.matcher(text);
        int start=0;
        while(web.find()){
            if(LOCAL.matcher(text.substring(start,web.start())).find())return true;
            try{
                java.net.URI uri=new java.net.URI(web.group());
                if(uri.getHost()==null||uri.getRawUserInfo()!=null)return true;
                String decoded=uri.getPath()+"?"+uri.getQuery()+"#"+uri.getFragment();
                if(java.util.regex.Pattern.compile("(?i)\\bfile:|(?<![a-z0-9])[a-z]:[\\\\/]|\\\\\\\\").matcher(decoded).find())return true;
            }catch(java.net.URISyntaxException bad){return true;}
            start=web.end();
        }
        return LOCAL.matcher(text.substring(start)).find();
    }
    static String unit(String key){return key.contains("um2")?"µm²":key.contains(".um")?"µm":key.endsWith(".px")?"px":"—";}
    static String refKey(String key){
        require(Arrays.asList(DetectionProfiles.DIMENSIONS).contains(key),"Campo inelegível","Ineligible field");
        return (key.startsWith("area")?"area.um2":key.startsWith("width")?"width.um":"length.um")+
            (key.contains(".max.")?".max":".min");
    }
    static String phase(String raw){
        String f=CatalogLabels.fold(raw).replaceAll("[-_ ]+"," ");
        if(Arrays.asList("pos resfriamento","post cooling","cooled","resfriado").contains(f))return "post";
        if(Arrays.asList("in natura","fresh","fresco","inicial","initial","post dilution","pos diluicao","general","geral").contains(f))return "general";
        return "";
    }
    static String reason(Revision r,String k){
        Properties d=r.data;
        String ph=phase(d.getProperty("phase",""));
        if(ph.isEmpty())return t("Esclareça a fase na referência","Clarify reference phase");
        if(d.getProperty("measurement","").trim().isEmpty()||source(d).isEmpty())return t("Falta método ou fonte","Missing method or source");
        if(k.endsWith(".min.um") && k.contains("post_cooling")!=ph.equals("post"))return t("Outra fase","Different phase");
        String src=refKey(k);
        String u=d.getProperty(src.substring(0,src.lastIndexOf('.'))+".unit",unit(k));
        if(!unit(k).equals(u)||!"1".equals(d.getProperty("schema")))return t("Unidade incerta","Uncertain unit");
        String raw=d.getProperty(src);
        if(raw==null)return t("Extremo ausente","Missing extreme");
        double n=Double.parseDouble(raw);
        return Double.isFinite(n)&&n>0?"":t("Extremo inválido","Invalid extreme");
    }
    static String key(Revision r){return r.id+"@"+r.version;}
    static Properties proposal(DetectionProfiles repo,Profile p,Revision ref,String why,String field,Double previous,double proposed){
        return proposal(repo,p,ref,why,field,previous,proposed,false);
    }
    static Properties proposal(DetectionProfiles repo,Profile p,Revision ref,String why,String field,Double previous,double proposed,boolean confirmed){
        Properties d=ref.data;
        String x=stain(d.getProperty("stain",""));
        require(!x.isEmpty(),
            "Coloração desconhecida","Unknown stain");
        require("combined".equals(p.kind)&&!p.archived&&!LegacyProfileGate.matches(p)&&!p.stain.isEmpty()&&repo.dependencies(p).isEmpty(),
            "Selecione uma combinação editável com componentes fixados.","Select an editable combination with pinned components.");
        require(!x.isEmpty()&&SpeciesSettings.sameTaxon(d.getProperty("species",""),p.species),
            "Confirme espécie e coloração de origem.","Verify species and source stain.");
        require(x.equals(p.stain)||confirmed,"Confirme a transferência.","Confirm use across stains.");
        Properties e=new Properties();
        if(!x.equals(p.stain)){
            e.setProperty("ack","true");e.setProperty("ack.utc",Instant.now().toString());
            e.setProperty("before.revision",""+p.version);
        }
        e.setProperty("schema","1");e.setProperty("reference",key(ref));e.setProperty("sha",d.getProperty("integrity.sha256"));
        for(String k:new String[]{"species","stain","phase","measurement","preparation"})e.setProperty(k,d.getProperty(k,""));
        e.setProperty("source",source(d));e.setProperty("why",why.trim());
        // Only free text can contain personal paths. A Base64 hash may itself start with '/'.
        for(String k:new String[]{"species","stain","phase","measurement","preparation","source","why"})
            require(!localPath(e.getProperty(k)),"Remova caminhos pessoais.","Remove personal paths.");
        e.setProperty("target",p.stain);e.setProperty("taxon",p.species);e.setProperty("taxon.uuid",SpeciesSettings.taxonIdentity(d.getProperty("species")));e.setProperty("before",p.id);
        e.setProperty("before.hash",digest(repo,p));e.setProperty("action",field==null?"review":"import");
        if(field!=null){
            String issue=reason(ref,field);require(issue.isEmpty(),issue,issue);
            require(Double.isFinite(proposed)&&proposed>0,"Limite inválido","Invalid limit");
            e.setProperty("field",field);e.setProperty("from",refKey(field));e.setProperty("unit",unit(field));
            e.setProperty("original",d.getProperty(refKey(field)));e.setProperty("previous",Objects.toString(previous,""));
            e.setProperty("previous.effective",Objects.toString(repo.effective(p).v.get(field),""));
            e.setProperty("proposed",""+proposed);
        }
        return e;
    }
    void append(DetectionProfiles repo,Profile after,Properties raw){
        Properties e=(Properties)raw.clone();
        e.setProperty("after",after.id);e.setProperty("after.hash",digest(repo,after));
        e.setProperty("component.species",after.speciesProfileId);e.setProperty("component.stain",after.stainProfileId);
        e.setProperty("utc",Instant.now().toString());String k=e.getProperty("field");
        if(k!=null){
            String end=Objects.toString(after.values.get(k),"");
            e.setProperty("final",end);
            e.setProperty("adjusted",String.valueOf(end.isEmpty()||Double.compare(Double.parseDouble(e.getProperty("original")),Double.parseDouble(e.getProperty("proposed")))!=0||!end.equals(e.getProperty("proposed"))));
        }
        String id=UUID.randomUUID().toString();e.setProperty("event",id);
        e.setProperty("integrity.sha256",hash(e));events.put(id,e);
    }
    boolean protects(String id){
        for(Properties e:events.values())if(id.equals(e.getProperty("before"))||id.equals(e.getProperty("after"))||id.equals(e.getProperty("reference")))return true;
        return !problem.isEmpty();
    }
    boolean revoked(String id){
        for(Properties e:events.values())if(id.equals(e.getProperty("revokes")))return true;
        return false;
    }
    void write(Properties all){
        all.setProperty("trail.version","1");
        int i=0;
        for(Properties e:events.values()){
            String prefix="trail."+(i++)+".";
            for(String k:e.stringPropertyNames())all.setProperty(prefix+k,e.getProperty(k));
        }
        all.setProperty("trail.count",""+i);all.setProperty("integrity.sha256",hash(all));
    }
    void read(Properties all){
        events.clear();problem="";
        if(!all.containsKey("trail.version")&&!all.containsKey("integrity.sha256")&&all.stringPropertyNames().stream().noneMatch(k->k.startsWith("trail.")))return;
        if(!hash(all).equals(all.getProperty("integrity.sha256"))||!"1".equals(all.getProperty("trail.version"))){
            problem=t("Catálogo de perfis corrompido. Escrita e novo uso bloqueados.","Profile catalog corrupt. Writes and new use blocked.");return;
        }
        int n=Integer.parseInt(all.getProperty("trail.count"));
        for(int i=0;i<n;i++){
            Properties e=new Properties();String prefix="trail."+i+".";
            for(String k:all.stringPropertyNames())if(k.startsWith(prefix))e.setProperty(k.substring(prefix.length()),all.getProperty(k));
            events.put(e.getProperty("event"),e);
        }
    }
    void verify(DetectionProfiles repo)throws IOException{
        if(!problem.isEmpty())throw new IOException(problem);
        if(events.isEmpty())return;
        Map<String,Revision> refs=new HashMap<>();
        for(Revision r:new ReferenceStore().all())refs.put(key(r),r);
        for(Properties e:events.values()){
            Revision r=refs.get(e.getProperty("reference"));
            Profile a=repo.find(e.getProperty("before")),b=repo.find(e.getProperty("after"));
            if(!hash(e).equals(e.getProperty("integrity.sha256"))||r==null||a==null||b==null||
                !e.getProperty("sha").equals(r.data.getProperty("integrity.sha256"))||
                !digest(repo,a).equals(e.getProperty("before.hash"))||!digest(repo,b).equals(e.getProperty("after.hash"))||
                !SpeciesSettings.sameTaxon(r.data.getProperty("species"),a.species)||
                !SpeciesSettings.taxonIdentity(r.data.getProperty("species")).equals(e.getProperty("taxon.uuid")))
                throw new IOException(t("Vínculo indisponível. Confira a revisão e o perfil. ","Link unavailable. Verify revision and profile. ")+e.getProperty("reference"));
            if("import".equals(e.getProperty("action"))){
                String field=e.getProperty("field");
                if(!reason(r,field).isEmpty()||!refKey(field).equals(e.getProperty("from"))||
                    !unit(field).equals(e.getProperty("unit"))||!r.data.getProperty(refKey(field)).equals(e.getProperty("original"))||
                    !Objects.toString(b.values.get(field),"").equals(e.getProperty("final"))||!a.species.equals(b.species)||!a.stain.equals(b.stain))
                    throw new IOException(t("Importação inconsistente","Inconsistent import"));
            }
        }
    }
}
