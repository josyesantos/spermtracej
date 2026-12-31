package spermtracej.v088test;

import java.io.*;
import java.nio.file.*;
import java.nio.channels.*;
import static spermtracej.v088test.PortableProjects.t;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;

/** Versioned, persisted detector profile layers. Values are copied into each project for reproducibility. */
final class DetectionProfiles {
    static final String IN_DEVELOPMENT="in_development", VALIDATED="validated", UNCONFIGURED="unconfigured";
    static final String REFERENCE_COMBO="combo.sapajus-apella.eosina-nigrosina.v1";
    static final class Profile {
        boolean archived, neverActivated;
        String morphology="",guidance="";
        String id,kind,name,species,stain,status=IN_DEVELOPMENT,speciesProfileId="",stainProfileId="",parentProfileId="",parentSpecies=""; int version=1;
        LinkedHashMap<String,Double> values=new LinkedHashMap<String,Double>();
        Profile copy(){Profile p=new Profile();p.guidance=guidance;p.morphology=morphology;p.archived=archived;p.neverActivated=neverActivated;p.id=id;p.kind=kind;p.name=name;p.species=species;p.stain=stain;p.status=status;p.version=version;p.speciesProfileId=speciesProfileId;p.stainProfileId=stainProfileId;p.parentProfileId=parentProfileId;p.parentSpecies=parentSpecies;p.values.putAll(values);return p;}
        public String toString(){return name+" · v"+version+" · "+id;}
    }
    static final String[] DIMENSIONS={"area.min.um2","area.max.um2","length.min.um","length.post_cooling.min.um","length.max.um","width.min.um","width.post_cooling.min.um","width.max.um"};
    static boolean completeDimensions(Map<String,Double> values){
        for(String key:DIMENSIONS){
            Double x=values.get(key);
            if(x==null||!Double.isFinite(x)||x<=0)return false;
        }
        for(String axis:new String[]{"length","width"}){
            double max=values.get(axis+".max.um");
            if(values.get(axis+".min.um")>max || values.get(axis+".post_cooling.min.um")>max)return false;
        }
        return values.get("area.min.um2")<=values.get("area.max.um2");
    }
    static Parameters localReference(){
        DetectionProfiles reference=new DetectionProfiles();
        reference.ensureReference();
        return reference.effective(SpeciesSettings.id(SpeciesSettings.REFERENCE_SPECIES),SpeciesSettings.id(SpeciesSettings.REFERENCE_STAIN));
    }
    static final class Parameters {
        String guidance="";
        final LinkedHashMap<String,Double> v=new LinkedHashMap<String,Double>();
        Parameters(){this(defaultValues());}
        Parameters(Map<String,Double> values){v.putAll(values);}
        double get(String k){Double x=v.get(k);return x==null?0:x;}
        static LinkedHashMap<String,Double> defaultValues(){
            LinkedHashMap<String,Double> p=new LinkedHashMap<String,Double>();
            put(p,"window.radius.px",48);put(p,"gaussian.sigma.px",1);put(p,"core.radius.px",3);put(p,"background.inner_radius.px",30);put(p,"background.outer_radius.px",42);put(p,"background.min_samples",30);put(p,"background.sectors",16);put(p,"background.min_sector_samples",4);put(p,"contrast.min",3);
            put(p,"background.sector_variance_start",2.5);put(p,"background.sector_variance_span",1.25);put(p,"background.smoothing.radius.sectors",2);put(p,"threshold.fraction",0.5);put(p,"threshold.sector_fraction",0.04);put(p,"mask.radius.px",29);put(p,"morphology.open.radius.px",1);put(p,"morphology.close.radius.px",2);put(p,"seed.search_radius.px",9);put(p,"component.min_pixels",40);
            put(p,"ellipse.min_minor.px",5);put(p,"ellipse.max_major.px",65);put(p,"contour.angles",96);put(p,"search.offset.min.px",-4);put(p,"search.offset.max.px",4);put(p,"search.offset.step.px",0.5);put(p,"score.chroma_fraction",0.2);put(p,"score.chroma_min",2);put(p,"score.dark_weight",0.4);put(p,"score.dark_scale",3);put(p,"score.offset_penalty",0.04);
            put(p,"background.edge_weight",0.45);put(p,"background.edge_cap",2);put(p,"background.edge_probe.px",2);put(p,"background.contrast_fraction",0.25);put(p,"search.prior_smoothness",0.2);put(p,"length.shift.max.px",3);put(p,"ellipse.variance_floor",1.0/12.0);put(p,"sensitivity.shift.px",3);put(p,"score.dark_probe.px",3);put(p,"score.gradient_probe.px",1);put(p,"geometry.connectivity",8);put(p,"geometry.ellipse.mode",1);
            put(p,"calibration.scale_aware",0);put(p,"calibration.reference_um_per_px",0);return p;
        }
        private static void put(Map<String,Double> p,String k,double v){p.put(k,v);}
        Parameters merged(Profile species,Profile stain,Profile combination){LinkedHashMap<String,Double> all=defaultValues();if(species!=null)all.putAll(species.values);if(stain!=null)all.putAll(stain.values);if(combination!=null)all.putAll(combination.values);return new Parameters(all);}
        String snapshot(){Properties p=new Properties();if(!guidance.isEmpty())p.setProperty(Guidance.KEY,guidance);for(Map.Entry<String,Double> e:v.entrySet())p.setProperty(e.getKey(),Double.toString(e.getValue()));try{ByteArrayOutputStream b=new ByteArrayOutputStream();p.store(b,"SpermTraceJ detector parameter snapshot");return Base64.getEncoder().encodeToString(b.toByteArray());}catch(Exception e){return "";}}
        static Parameters fromSnapshot(String snapshot){if(snapshot==null||snapshot.isEmpty())return new Parameters();try{Properties p=new Properties();p.load(new ByteArrayInputStream(Base64.getDecoder().decode(snapshot)));LinkedHashMap<String,Double> v=defaultValues();String guide=(String)p.remove(Guidance.KEY);for(String k:p.stringPropertyNames())v.put(k,Double.parseDouble(p.getProperty(k)));Parameters result=new Parameters(v);if(guide!=null)result.guidance=guide;return result;}catch(Exception e){return new Parameters();}}
    }
    private final LinkedHashMap<String,Profile> profiles=new LinkedHashMap<String,Profile>();
    private final Properties active=new Properties();
    private static File file(){return new File(new File(System.getProperty("user.home"),".sperm-morphometry"),"detection-profiles.properties");}
    final ProfileTrail trail=new ProfileTrail();
    static final String NONE="@none";
    DetectionProfiles(){reset();}
    private DetectionProfiles(String issue){trail.problem=issue;}
    static DetectionProfiles unavailable(String issue){return new DetectionProfiles(issue);}
    private void reset(){
        profiles.clear();active.clear();trail.events.clear();trail.problem="";load();
        try{trail.verify(this);}catch(Exception e){trail.problem=String.valueOf(e.getMessage());}
    }
    String dependencies(Profile p){
        if(!trail.problem.isEmpty())return trail.problem;
        if(!Guidance.valid(p.guidance,p.species,p.stain))return Guidance.invalid();
        if(!p.morphology.isEmpty()&&!MorphologyWindow.valid(p.morphology))return t("Morfotipo inválido.","Invalid morphology.");
        if(!"combined".equals(p.kind))return "";
        for(String type:new String[]{"species","stain"}){
            boolean species=type.equals("species");
            String id=species?p.speciesProfileId:p.stainProfileId;
            if(NONE.equals(id))continue;
            if(id.isEmpty())return t("Herança dinâmica antiga. Revise a origem e salve uma versão fixa.","Legacy dynamic inheritance. Review sources and save a pinned revision.");
            Profile c=find(id);
            if(c==null||c.archived||LegacyProfileGate.matches(c)||!type.equals(c.kind)||
                !(species?p.species.equals(c.species):p.stain.equals(c.stain)))
                return t("Componente ausente, incompatível ou arquivado: ","Missing, incompatible or archived component: ")+id;
        }
        return "";
    }
    void pin(Profile p){
        if(!"combined".equals(p.kind))return;
        Profile sp=component("species",p.species),st=component("stain",p.stain);
        if(p.speciesProfileId.isEmpty())p.speciesProfileId=sp==null?NONE:sp.id;
        if(p.stainProfileId.isEmpty())p.stainProfileId=st==null?NONE:st.id;
    }
    static String invalid(Map<String,Double> values){
        for(String k:DIMENSIONS){
            Double v=values.get(k);if(v==null)continue;
            if(!Double.isFinite(v)||v<=0)return k+t(" deve ser positivo e finito"," must be positive and finite");
            String upper=k.replace(".post_cooling","").replace(".min.",".max.");
            if(values.containsKey(upper)&&v>values.get(upper))return k+" > "+upper;
        }
        return "";
    }
    synchronized void record(Profile p,Properties event){
        if(find(p.id)!=p||!p.id.equals(event.getProperty("before"))||!dependencies(p).isEmpty())throw new IllegalStateException(t("Reabra o perfil","Reopen profile"));
        trail.append(this,p,event);save();
    }
    synchronized void revoke(String id){
        Properties row=trail.events.get(id);
        if(row==null||!"review".equals(row.getProperty("action"))||trail.revoked(id))throw new IllegalStateException(id);
        Properties event=(Properties)row.clone();event.setProperty("action","revoke");event.setProperty("revokes",id);
        record(find(row.getProperty("before")),event);
    }
    private void ensureReference(){
        String s="sapajus-apella",t="eosina-nigrosina";
        if(find("species."+s+".v1")==null){Profile p=make("species."+s+".v1","species","Sapajus apella",s,"",IN_DEVELOPMENT);profiles.put(p.id,p);}
        if(find("stain."+t+".v1")==null){Profile p=make("stain."+t+".v1","stain","Eosina-Nigrosina",s,t,IN_DEVELOPMENT);for(String k:new String[]{"gaussian.sigma.px","core.radius.px","background.inner_radius.px","background.outer_radius.px","background.min_samples","background.sectors","background.min_sector_samples","contrast.min","background.sector_variance_start","background.sector_variance_span","threshold.fraction","threshold.sector_fraction","background.edge_weight","background.edge_cap","background.edge_probe.px","background.contrast_fraction"})p.values.put(k,Parameters.defaultValues().get(k));p.values.put("color.space.cielab",1.0);profiles.put(p.id,p);}
        if(find(REFERENCE_COMBO)==null){Profile p=make(REFERENCE_COMBO,"combined","Sapajus apella + Eosina-Nigrosina",s,t,IN_DEVELOPMENT);p.speciesProfileId="species."+s+".v1";p.stainProfileId="stain."+t+".v1";profiles.put(p.id,p);}
        Profile reference=find(REFERENCE_COMBO);if(reference.speciesProfileId.isEmpty())reference.speciesProfileId="species."+s+".v1";if(reference.stainProfileId.isEmpty())reference.stainProfileId="stain."+t+".v1";
        if(active.getProperty("component.species."+s)==null)active.setProperty("component.species."+s,"species."+s+".v1");
        if(active.getProperty("component.stain."+t)==null)active.setProperty("component.stain."+t,"stain."+t+".v1");
        if(active.getProperty("combo."+s+"."+t)==null)active.setProperty("combo."+s+"."+t,REFERENCE_COMBO);
        // Built-in templates stay in memory until the user saves a profile.
    }
    private static Profile make(String id,String kind,String name,String species,String stain,String status){Profile p=new Profile();p.id=id;p.kind=kind;p.name=name;p.species=species;p.stain=stain;p.status=status;return p;}
    synchronized Profile find(String id){return profiles.get(id);}
    synchronized Collection<Profile> all(){return new ArrayList<Profile>(profiles.values());}
    synchronized Profile component(String kind,String componentId){String id=active.getProperty("component."+kind+"."+componentId);return find(id);}
    synchronized Profile combination(String speciesId,String stainId){return find(active.getProperty("combo."+speciesId+"."+stainId));}
    synchronized boolean configured(String speciesId,String stainId){Profile p=combination(speciesId,stainId);return p!=null&&"combined".equals(p.kind)&&speciesId.equals(p.species)&&stainId.equals(p.stain)&&ready(p);}
    synchronized Parameters effective(String speciesId,String stainId){return effective(combination(speciesId,stainId),speciesId,stainId);}
    synchronized Parameters effective(Profile combo){return effective(combo,combo==null?"":combo.species,combo==null?"":combo.stain);}
    private Parameters effective(Profile combo,String speciesId,String stainId){
        if(combo!=null&&LegacyProfileGate.matches(combo.id))return new Parameters(combo.values);
        Profile sp=combo!=null&&!combo.speciesProfileId.isEmpty()?find(combo.speciesProfileId):component("species",speciesId);Profile st=combo!=null&&!combo.stainProfileId.isEmpty()?find(combo.stainProfileId):component("stain",stainId);return new Parameters().merged(sp,st,combo);}
    synchronized String combinationId(String speciesId,String stainId){Profile p=combination(speciesId,stainId);return p==null?"unconfigured:"+speciesId+"+"+stainId:p.id;}
    synchronized String status(String speciesId,String stainId){Profile p=combination(speciesId,stainId);return configured(speciesId,stainId)?p.status:UNCONFIGURED;}
    static boolean builtin(Profile p){
        return REFERENCE_COMBO.equals(p.id)||"species.sapajus-apella.v1".equals(p.id)||"stain.eosina-nigrosina.v1".equals(p.id);
    }
    boolean isActive(Profile p){return active.containsValue(p.id);}
    String origin(Profile p,String key){
        if(p.values.containsKey(key))return p.id;
        if(LegacyProfileGate.matches(p))return "—";
        if("combined".equals(p.kind)){
            Profile st=p.stainProfileId.isEmpty()?component("stain",p.stain):find(p.stainProfileId);
            Profile sp=p.speciesProfileId.isEmpty()?component("species",p.species):find(p.speciesProfileId);
            if(st!=null&&st.values.containsKey(key))return st.id;
            if(sp!=null&&sp.values.containsKey(key))return sp.id;
        }
        return Parameters.defaultValues().containsKey(key)?t("Geral","General"):"—";
    }
    boolean ready(Profile p){
        if(p==null||p.archived||!invalid(p.values).isEmpty()||!dependencies(p).isEmpty()||LegacyProfileGate.matches(p))return false; // historical entries are read-only
        if("combined".equals(p.kind)){
            Profile sp=find(p.speciesProfileId),st=find(p.stainProfileId);
            return (sp==null||!sp.archived)&&(st==null||!st.archived)&&completeDimensions(effective(p).v);
        }
        if("species".equals(p.kind))return completeDimensions(p.values);
        return !p.values.isEmpty();
    }
    boolean currentDisk(){
        try{return Arrays.equals(disk,file().exists()?Files.readAllBytes(file().toPath()):null);}
        catch(IOException ex){return false;}
    }
    // Missing dimensions are legal for a manual project, never for automatic proposals.
    boolean linkable(Profile p){
        if(p==null||find(p.id)!=p||!"combined".equals(p.kind)||p.archived||LegacyProfileGate.matches(p)
            ||p.version<1||!p.id.endsWith(".v"+p.version)||p.species.isEmpty()||p.stain.isEmpty()
            ||!dependencies(p).isEmpty()||!invalid(p.values).isEmpty()||!stored(p))return false;
        Map<String,Double> values=effective(p).v;
        return invalid(values).isEmpty()&&values.values().stream().allMatch(v->v!=null&&Double.isFinite(v));
    }
    boolean stored(Profile p){
        if(disk==null)return false;
        Properties rows=new Properties();
        try{
            rows.load(new ByteArrayInputStream(disk));
            int count=Integer.parseInt(rows.getProperty("profile.count"));
            for(int i=0;i<count;i++){
                String k="profile."+i+".";
                if(!p.id.equals(rows.getProperty(k+"id")))continue;
                for(String key:new String[]{"species","stain","kind","version"})
                    if(!Objects.equals(rows.getProperty(k+key),key.equals("species")?p.species:key.equals("stain")?p.stain:key.equals("kind")?p.kind:""+p.version))return false;
                Map<String,Double> saved=new HashMap<>();
                String prefix=k+"value.";
                for(String key:rows.stringPropertyNames())if(key.startsWith(prefix))saved.put(key.substring(prefix.length()),Double.valueOf(rows.getProperty(key)));
                return p.guidance.equals(rows.getProperty(k+Guidance.KEY,""))&&p.morphology.equals(rows.getProperty(k+"head.morphology",""))&&saved.equals(p.values)&&p.speciesProfileId.equals(rows.getProperty(k+"species.profile.id",""))&&p.stainProfileId.equals(rows.getProperty(k+"stain.profile.id",""));
            }
        }catch(Exception ignored){return false;}
        return false;
    }
    // Protect this revision from draft deletion without changing any local default.
    synchronized void protectProjectUse(Profile p){
        if(!linkable(p)||!currentDisk())
            throw new IllegalStateException(t("Versão indisponível. Reabra a configuração.","Revision unavailable. Reopen setup."));
        p.neverActivated=false;save();
    }
    synchronized void activate(Profile p){
        if(p==null||find(p.id)!=p||p.archived||LegacyProfileGate.matches(p)||!ready(p))throw new IllegalStateException(t("Perfil incompleto ou arquivado.","Incomplete or archived profile."));
        String key="combined".equals(p.kind)?"combo."+p.species+"."+p.stain:"component."+p.kind+"."+("species".equals(p.kind)?p.species:p.stain);
        p.neverActivated=false;active.setProperty(key,p.id);save();
    }
    synchronized Profile create(String kind,String name,String species,String stain,Profile base){
        if(LegacyProfileGate.matches(base))throw new IllegalStateException(t(
            "Perfil histórico protegido contra cópia.","Historical profile cannot be duplicated."));
        String sid=SpeciesSettings.id(species),tid=SpeciesSettings.id(stain);
        Profile p=make("custom."+UUID.randomUUID()+".v1",kind,name,sid,tid,IN_DEVELOPMENT);
        p.neverActivated=true;
        if(base!=null){
            if("combined".equals(kind)&&sid.equals(base.species))p.morphology=base.morphology;
            p.parentProfileId=base.id;p.parentSpecies=base.species;
            p.values.putAll("combined".equals(base.kind)?effective(base).v:base.values);
        }
        if("combined".equals(kind)){
            Profile sp=component("species",sid),st=component("stain",tid);
            p.speciesProfileId=sp==null?"":sp.id;p.stainProfileId=st==null?"":st.id;
        }
        pin(p);profiles.put(p.id,p);save();return p;
    }
    synchronized void deactivate(Profile p){
        if(find(p.id)!=p||!isActive(p))throw new IllegalStateException(t("Perfil já inativo.","Profile already inactive."));
        for(String k:active.stringPropertyNames())if(p.id.equals(active.getProperty(k)))active.setProperty(k,"");
        save();
    }
    synchronized void archive(Profile p,boolean flag){
        if(find(p.id)!=p||builtin(p)||isActive(p))throw new IllegalStateException(t("Perfil interno ou ativo protegido.","Built-in or active profile is protected."));
        if(flag)for(Profile x:profiles.values())if(isActive(x)&&(p.id.equals(x.speciesProfileId)||p.id.equals(x.stainProfileId)))
            throw new IllegalStateException(t("Componente de um perfil ativo.","Component of an active profile."));
        p.archived=flag;save();
    }
    synchronized List<String> familyIds(Profile selected){
        if(selected==null||find(selected.id)!=selected)throw new IllegalStateException(t("Seleção desatualizada.","Stale selection."));
        String prefix=selected.id.replaceFirst("[.]v[0-9]+$","")+".v";
        List<String> ids=new ArrayList<>();
        for(Profile member:profiles.values())if(member.id.startsWith(prefix))ids.add(member.id);
        ids.sort(Comparator.comparingInt(id->find(id).version));
        return ids;
    }

    synchronized void checkDraftFamily(Profile selected,List<String> confirmed,
                                      java.util.function.Predicate<String> inSession, File project){
        List<String> ids=familyIds(selected);
        for(String id:ids)if(trail.protects(id))throw new IllegalStateException(t("Vínculo protegido","Protected link"));
        if(!ids.equals(confirmed)||ids.isEmpty())throw new IllegalStateException(t("A lista de versões mudou.","The revision list changed."));
        String family=selected.id.replaceFirst("[.]v[0-9]+$","");
        if(!family.matches("custom[.][0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            throw new IllegalStateException(t("Identidade protegida: ","Protected identity: ")+family);
        Set<String> members=new HashSet<>(ids);
        for(int i=0;i<ids.size();i++){
            Profile p=find(ids.get(i));
            if(!p.id.equals(family+".v"+(i+1))||p.version!=i+1)
                throw new IllegalStateException(t("Histórico incompleto: ","Incomplete revision history: ")+p.id);
            if(isActive(p)||!p.neverActivated||!IN_DEVELOPMENT.equals(p.status))
                throw new IllegalStateException(t("Ativação, uso anterior ou histórico desconhecido: ","Activation, past use or unknown history: ")+p.id);
            if(inSession.test(p.id))throw new IllegalStateException(t("Projeto aberto: ","Open project: ")+p.id);
        }
        for(Profile p:profiles.values())if(!members.contains(p.id)){
            for(String link:Arrays.asList(p.parentProfileId,p.speciesProfileId,p.stainProfileId))
                if(members.contains(link))throw new IllegalStateException(t("Perfil dependente: ","Dependent profile: ")+p.name+" · "+p.id+" → "+link);
        }
        checkRecords(members,project);
    }

    private static void checkRecords(Set<String> ids,File open){
        Set<File> projects=new LinkedHashSet<>();
        if(open!=null)projects.add(open);
        Path refs=new ReferenceStore().directory;
        try{
            if(!Files.notExists(refs)){
                try(java.util.stream.Stream<Path> paths=Files.walk(refs)){
                    Iterator<Path> files=paths.iterator();
                    while(files.hasNext()){
                        Path path=files.next();
                        if(Files.isSymbolicLink(path))throw new IOException(path.toString());
                        if(!path.toString().endsWith(".properties"))continue;
                        Properties data=new Properties();
                        try(InputStream in=Files.newInputStream(path)){data.load(in);}
                        checkRecordIds(ids,data,path.toString());
                        String recorded=data.getProperty("project","");
                        if(!recorded.isEmpty())projects.add(new File(recorded));
                    }
                }
            }
            for(File file:projects){
                try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(file)){
                    byte[] raw=ProjetoSapajus.bytes(zip,"project.properties",ProjetoSapajus.MAX_PROPERTIES_ENTRY_BYTES);
                    Properties data=new Properties();data.load(new ByteArrayInputStream(raw));
                    PortableProjects.checkManifest(data);checkRecordIds(ids,data,file.toString());
                }
            }
        }catch(IOException|UncheckedIOException|IllegalArgumentException ex){
            throw new IllegalStateException(t("Não foi possível verificar o vínculo. Use Arquivar. ","Could not verify the link. Use Archive. ")+ex.getMessage(),ex);
        }
    }
    private static void checkRecordIds(Set<String> ids,Properties data,String origin){
        for(String value:data.stringPropertyNames())for(String id:ids)
            if(data.getProperty(value).contains(id) && java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(id)+"(?![0-9])").matcher(data.getProperty(value)).find())
                throw new IllegalStateException(t("Vínculo registrado em ","Link recorded in ")+origin+" · "+id);
    }

    synchronized void deleteDraftFamily(Profile selected,List<String> confirmed,
                                        java.util.function.Predicate<String> inSession,File project){
        checkDraftFamily(selected,confirmed,inSession,project);
        for(String id:confirmed)profiles.remove(id);
        save();
    }
    synchronized void deleteDraft(Profile p){
        if(trail.protects(p.id)||builtin(p)||!p.neverActivated||isActive(p)||!p.id.startsWith("custom."))
            throw new IllegalStateException(t("Uso histórico possível. Utilize o arquivamento.","Historical use is possible. Use archiving."));
        String root=p.id.substring(0,p.id.lastIndexOf(".v")+2);
        List<String> links=new ArrayList<>();
        for(Profile x:profiles.values()){
            if(x==p)continue;
            if(x.id.startsWith(root))links.add((x.version<p.version?t("Versão anterior","Earlier revision"):t("Versão posterior","Later revision"))+" · "+x.id);
            else if(p.id.equals(x.parentProfileId)||p.id.equals(x.speciesProfileId)||p.id.equals(x.stainProfileId))
                links.add(t("Perfil dependente","Dependent profile")+" · "+x.id);
        }
        if(!links.isEmpty())throw new IllegalStateException(t("Use Arquivar para preservar o histórico.","Use Archive to preserve history.")+"\n"+String.join("\n",links));
        profiles.remove(p.id);save();
    }
    synchronized Profile saveNewVersion(Profile old,String name,Map<String,Double> values){return saveNewVersion(old,name,values,Collections.emptyList());}
    synchronized Profile saveNewVersion(Profile old,String name,Map<String,Double> values,List<Properties> imports){
        return saveNewVersion(old,name,values,imports,old==null?"":old.morphology);
    }
    synchronized Profile saveNewVersion(Profile old,String name,Map<String,Double> values,List<Properties> imports,String morphology){
        return saveNewVersion(old,name,values,imports,morphology,old==null?"":old.guidance);
    }
    synchronized Profile saveNewVersion(Profile old,String name,Map<String,Double> values,java.util.List<Properties> imports,String morphology,String guidance){
        if(morphology==null||!morphology.isEmpty()&&!MorphologyWindow.valid(morphology))
            throw new IllegalArgumentException(t("Morfotipo inválido.","Invalid morphology."));
        if(old==null||old.archived||old!=find(old.id))throw new IllegalStateException(t("Reabra o perfil.","Reopen profile."));
        if(LegacyProfileGate.matches(old))throw new IllegalStateException(t(
            "Perfil histórico protegido contra revisão.","Historical profile cannot be revised."));String root=old.id.replaceFirst("\\.v[0-9]+$","");int next=1;for(Profile x:profiles.values())if(x.id.startsWith(root+".v"))next=Math.max(next,x.version+1);Profile p=old.copy();p.guidance=guidance;p.morphology=morphology;p.version=next;p.id=root+".v"+p.version;p.name=name==null?old.name:name;p.status=IN_DEVELOPMENT;p.values.clear();p.values.putAll(values);pin(p);
        String issue=dependencies(p);
        if(issue.isEmpty())issue=invalid("combined".equals(p.kind)?effective(p).v:p.values);
        if(!issue.isEmpty())throw new IllegalArgumentException(issue);
        if(p.guidance.equals(old.guidance)&&p.morphology.equals(old.morphology)&&p.values.equals(old.values)&&p.name.equals(old.name)&&p.speciesProfileId.equals(old.speciesProfileId)&&p.stainProfileId.equals(old.stainProfileId))
            throw new IllegalArgumentException(t("Sem alterações.","No changes."));
        for(Properties e:imports)if(!old.id.equals(e.getProperty("before"))||!"import".equals(e.getProperty("action")))throw new IllegalArgumentException("Invalid target");
        profiles.put(p.id,p);p.neverActivated=true;
        for(Properties e:imports)trail.append(this,p,e);
        save();return p;}
    private static final java.util.regex.Pattern KEYS=java.util.regex.Pattern.compile(
        "schema\\.version|profile\\.count|active\\..+|trail\\.(version|count|\\d+\\..+)|integrity\\.sha256"
        +"|profile\\.\\d+\\.(id|kind|name|species|stain|status|archived|never\\.activated|version|species\\.profile\\.id|stain\\.profile\\.id|parent\\.profile\\.id|parent\\.species|head\\.morphology|value\\..+|"
        +java.util.regex.Pattern.quote(Guidance.KEY)+")");
    private byte[] disk;
    private Properties storedCatalog=new Properties();
    private void checkCatalog(Properties p)throws IOException{
        FileContract.requireKnown(p,KEYS,file().getName());
        if(!"1".equals(p.getProperty("schema.version","1"))||!p.containsKey("profile.count"))
            throw FileContract.incompatible(file().getName());
        int count=Integer.parseInt(p.getProperty("profile.count"));
        if(count<0||count>100000)throw FileContract.incompatible(file().getName());
        Set<String> ids=new HashSet<>();
        for(int i=0;i<count;i++){
            String prefix="profile."+i+".";
            String id=p.getProperty(prefix+"id","");
            if(id.isEmpty()||!ids.add(id))throw FileContract.incompatible(file().getName());
        }
        for(String key:p.stringPropertyNames())if(key.startsWith("profile.")&&!key.equals("profile.count")){
            int index=Integer.parseInt(key.substring("profile.".length(),key.indexOf('.', "profile.".length())));
            if(index>=count)throw FileContract.incompatible(key);
            if(key.contains(".value."))Double.parseDouble(p.getProperty(key));
        }
    }
    private void load(){disk=null;storedCatalog=new Properties();File f=file();if(Files.notExists(f.toPath()))return;Properties all=new Properties();try{disk=Files.readAllBytes(f.toPath());all.load(new ByteArrayInputStream(disk));checkCatalog(all);storedCatalog=all;}catch(Exception ex){throw new IllegalStateException(t("Perfis locais incompatíveis ou ilegíveis. Arquivo preservado.","Unsupported or unreadable local profiles. File preserved."),ex);}trail.read(all);int n=integer(all,"profile.count",0);for(int i=0;i<n;i++){String q="profile."+i+".";Profile p=make(all.getProperty(q+"id",""),all.getProperty(q+"kind","combined"),all.getProperty(q+"name",""),all.getProperty(q+"species",""),all.getProperty(q+"stain",""),all.getProperty(q+"status",IN_DEVELOPMENT));p.guidance=all.getProperty(q+Guidance.KEY,"");p.morphology=all.getProperty(q+"head.morphology","");p.archived=Boolean.parseBoolean(all.getProperty(q+"archived"));p.neverActivated=Boolean.parseBoolean(all.getProperty(q+"never.activated"));p.version=integer(all,q+"version",1);p.speciesProfileId=all.getProperty(q+"species.profile.id","");p.stainProfileId=all.getProperty(q+"stain.profile.id","");p.parentProfileId=all.getProperty(q+"parent.profile.id","");p.parentSpecies=all.getProperty(q+"parent.species","");for(String k:all.stringPropertyNames())if(k.startsWith(q+"value."))try{p.values.put(k.substring((q+"value.").length()),Double.parseDouble(all.getProperty(k)));}catch(Exception ignored){}if(!p.id.isEmpty())profiles.put(p.id,p);}for(String k:all.stringPropertyNames())if(k.startsWith("active."))active.setProperty(k.substring(7),all.getProperty(k));}
    private static int integer(Properties p,String k,int d){try{return Integer.parseInt(p.getProperty(k,""+d));}catch(Exception e){return d;}}
    private synchronized void save(){
        if(!trail.problem.isEmpty())throw new IllegalStateException(trail.problem);
        try{
            new ReferenceStore().locked(()->{trail.verify(this);commit();return null;});
        }catch(Exception failure){
            reset();throw new IllegalStateException(failure.getMessage(),failure);
        }
    }
    private void commit(){Properties p=FileContract.extensions(storedCatalog);FileContract.stamp(p);p.setProperty("schema.version","1");p.setProperty("profile.count",Integer.toString(profiles.size()));int i=0;for(Profile x:profiles.values()){String q="profile."+(i++)+".";if(!x.guidance.isEmpty())p.setProperty(q+Guidance.KEY,x.guidance);if(!x.morphology.isEmpty())p.setProperty(q+"head.morphology",x.morphology);p.setProperty(q+"archived",String.valueOf(x.archived));p.setProperty(q+"never.activated",String.valueOf(x.neverActivated));p.setProperty(q+"id",x.id);p.setProperty(q+"kind",x.kind);p.setProperty(q+"name",x.name);p.setProperty(q+"species",x.species);p.setProperty(q+"stain",x.stain);p.setProperty(q+"status",x.status);p.setProperty(q+"version",Integer.toString(x.version));p.setProperty(q+"species.profile.id",x.speciesProfileId);p.setProperty(q+"stain.profile.id",x.stainProfileId);p.setProperty(q+"parent.profile.id",x.parentProfileId);p.setProperty(q+"parent.species",x.parentSpecies);for(Map.Entry<String,Double> v:x.values.entrySet())p.setProperty(q+"value."+v.getKey(),Double.toString(v.getValue()));}for(String k:active.stringPropertyNames())p.setProperty("active."+k,active.getProperty(k));trail.write(p);Path f=file().toPath();
        try{
            Files.createDirectories(f.getParent());
            try(FileChannel channel=FileChannel.open(f.resolveSibling("profiles.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);FileLock lock=channel.lock()){
                byte[] current=Files.exists(f)?Files.readAllBytes(f):null;
                if(!Arrays.equals(current,disk))throw new IOException(t("Os perfis mudaram em outra janela. Reabra o gerenciador.","Profiles changed in another window. Reopen the manager."));
                ByteArrayOutputStream data=new ByteArrayOutputStream();p.store(data,"SpermTraceJ local profiles");
                byte[] bytes=data.toByteArray();Path tmp=Files.createTempFile(f.getParent(),"profiles-",".tmp");
                try{try(FileOutputStream out=new FileOutputStream(tmp.toFile())){out.write(bytes);out.getFD().sync();}
                    if(current!=null&&FileContract.legacy(storedCatalog))FileContract.backupLegacy(f,current);
                    Files.move(tmp,f,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                    disk=bytes;storedCatalog=p;
                }finally{Files.deleteIfExists(tmp);}
            }
        }catch(Exception ex){throw new IllegalStateException(ex.getMessage(),ex);}
    }
    static Map<String,Double> parseValues(String[] keys,String[] values){LinkedHashMap<String,Double> out=new LinkedHashMap<String,Double>();for(int i=0;i<keys.length;i++)try{out.put(keys[i],Double.parseDouble(values[i].trim().replace(',','.')));}catch(Exception ignored){}return out;}
    static String fmt(double d){DecimalFormat f=new DecimalFormat("0.########",DecimalFormatSymbols.getInstance(Locale.ROOT));return f.format(d);}
}
