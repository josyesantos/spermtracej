package spermtracej.v088test;

import java.util.*;
import java.io.*;
import static spermtracej.v088test.PortableProjects.t;

/** Optional immutable proposal specification. Absent on all pre-C8 profiles. */
final class Guidance {
    static final String KEY="proposal.guidance.v1";
    static final String OLD="mean-v1", MEAN="mean-v2", EXP="contrast-v1";
    static String label(int mode){
        return mode==1?t("Assistida por médias","Mean-guided"):mode==2?
            t("Forma e contraste (experimental)","Shape and contrast (experimental)"):
            t("Com limites dimensionais","With dimensional limits");
    }
    static String invalid(){return t("Configuração de proposta inválida. Confira a versão.","Invalid proposal configuration. Check revision.");}
    static void require(boolean ok){if(!ok)throw new IllegalArgumentException(invalid());}
    static String pack(Properties p){
        try{ByteArrayOutputStream out=new ByteArrayOutputStream();p.store(out,null);return Base64.getEncoder().encodeToString(out.toByteArray());}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    static Properties unpack(String s){
        try{Properties p=new Properties();p.load(new ByteArrayInputStream(Base64.getDecoder().decode(s)));return p;}
        catch(Exception e){throw new IllegalArgumentException(invalid());}
    }
    static String seal(Properties p){p.setProperty("integrity.sha256",ProfileTrail.hash(p));return pack(p);}
    static String create(int mode,DetectionProfiles repo,DetectionProfiles.Profile target,ReferenceStore.Revision r,String why)throws IOException{
        return create(mode,repo,target,r,why,false);
    }
    static String create(int mode,DetectionProfiles repo,DetectionProfiles.Profile target,ReferenceStore.Revision r,String why,boolean confirmed)throws IOException{
        if(mode==0)return "";
        require(mode==1||mode==2);
        Properties p=new Properties();
        if(mode==1){
            if(r==null)throw new IllegalArgumentException(t("Selecione uma referência com médias.","Select a reference with means."));
            new ReferenceStore().requireCurrent(r);
            p=ProfileTrail.proposal(repo,target,r,why,null,null,0,confirmed);
            p.setProperty("action","guidance");
            String name=r.data.getProperty("name","");
            require(!ProfileTrail.localPath(name));p.setProperty("name",name);
            int count=0;
            for(String key:ReferenceStore.measures){
                String raw=r.data.getProperty(key+".mean","");
                if(raw.isEmpty())continue;
                String unit=key.equals("area.um2")?"µm²":"µm";
                String actual=r.data.getProperty(key+".unit",unit).replace('μ','µ');
                if(!actual.equals(unit))throw new IllegalArgumentException(t("Unidade incorreta para ","Wrong unit for ")+key);
                double x=Double.parseDouble(raw);require(Double.isFinite(x)&&x>0);
                p.setProperty(key,raw);p.setProperty(key+".unit",unit);count++;
            }
            if(count==0)throw new IllegalArgumentException(t("Referência sem médias utilizáveis.","No usable means in reference."));
        }
        p.setProperty("target",target.stain);p.setProperty("taxon",target.species);
        p.setProperty("algorithm",mode==1?MEAN:EXP);
        return seal(p);
    }
    static Properties read(String raw){
        Properties p=unpack(raw);
        require(ProfileTrail.hash(p).equals(p.getProperty("integrity.sha256")));
        String algo=p.getProperty("algorithm");
        require(OLD.equals(algo)||MEAN.equals(algo)||EXP.equals(algo));
        if(OLD.equals(algo)||MEAN.equals(algo)){
            require(!p.getProperty("reference","").isEmpty()&&!p.getProperty("sha","").isEmpty());
            require(ProfileTrail.stain(p.getProperty("stain")).equals(p.getProperty("target"))||
                (OLD.equals(algo)?!p.getProperty("why","").trim().isEmpty():
                "true".equals(p.getProperty("ack"))&&java.time.Instant.parse(p.getProperty("ack.utc","")).toEpochMilli()>0
                &&!p.getProperty("before.hash","").isEmpty()&&Integer.parseInt(p.getProperty("before.revision",""))>0));
            int n=0;
            for(String k:ReferenceStore.measures)if(p.containsKey(k)){
                double v=Double.parseDouble(p.getProperty(k));require(v>0&&Double.isFinite(v));
                require((k.equals("area.um2")?"µm²":"µm").equals(p.getProperty(k+".unit")));n++;
            }
            require(n>0);
        }
        return p;
    }
    static boolean same(Properties e,ReferenceStore.Revision r,String target){
        return r!=null&&ProfileTrail.key(r).equals(e.getProperty("reference"))&&target.equals(e.getProperty("target"))
            &&r.data.getProperty("integrity.sha256","").equals(e.getProperty("sha"))
            &&("true".equals(e.getProperty("ack"))||!e.getProperty("why","").trim().isEmpty());
    }
    static String warning(){
        return t("As condições de coloração podem influenciar as dimensões espermáticas. Esta referência será utilizada apenas para orientar a detecção.",
            "Staining conditions may influence sperm dimensions. This reference will only guide detection.");
    }
    static boolean valid(String raw,String species,String stain){
        if(raw.isEmpty())return true;
        try{Properties p=read(raw);return species.equals(p.getProperty("taxon"))&&stain.equals(p.getProperty("target"));}
        catch(Exception e){return false;}
    }
    static int mode(String raw){return raw.isEmpty()?0:EXP.equals(read(raw).getProperty("algorithm"))?2:1;}
    static String summary(String raw,boolean full){
        try{
            int mode=mode(raw);String text=label(mode);
            if(mode!=1)return text;
            Properties p=read(raw);text+=" · "+p.getProperty("algorithm")+" · "+p.getProperty("name")+" · "+p.getProperty("reference").substring(0,8)+" v"+p.getProperty("reference").split("@")[1];
            if(!full)return text;
            String[] names={t("Área","Area"),t("Perímetro","Perimeter"),t("Comprimento","Length"),t("Largura","Width")};
            int i=0;for(String k:ReferenceStore.measures){
                if(p.containsKey(k))text+="\n"+names[i]+" "+p.getProperty(k)+" "+p.getProperty(k+".unit");i++;
            }
            return text+"\n"+p.getProperty("stain")+" → "+p.getProperty("target")+" · "+p.getProperty("phase","")+"\n"+p.getProperty("why","");
        }catch(Exception ex){return invalid();}
    }
    static String pin(DetectionProfiles repo,String raw,DetectionProfiles.Profile target,DetectionProfiles.Parameters params,HeadGeometry shape,String phase){
        if(raw.isEmpty())return "";
        Properties p=read(raw);
        p.setProperty("profile",target.id);p.setProperty("revision",""+target.version);
        if(MEAN.equals(p.getProperty("algorithm")))p.setProperty("profile.sha256",ProfileTrail.digest(repo,target));
        p.setProperty("strategy",shape.name());p.setProperty("morphology",target.morphology);
        p.setProperty("project.phase",phase==null?"":phase);
        p.setProperty("parameters",digest(params));return seal(p);
    }
    static String digest(DetectionProfiles.Parameters params){
        Properties values=new Properties();params.v.forEach((k,v)->{if(!k.equals("geometry.v1"))values.setProperty(k,v.toString());});
        return ProfileTrail.hash(values);
    }
    static boolean matches(SpeciesSettings s){
        try{
            Properties p=read(s.parameters.guidance);
            return s.profileVersion>0&&s.profileId.equals(p.getProperty("profile"))&&(""+s.profileVersion).equals(p.getProperty("revision"))
                &&s.geometry().name().equals(p.getProperty("strategy"))&&digest(s.parameters).equals(p.getProperty("parameters"))
                &&s.currentMorphology().equals(p.getProperty("morphology"))
                &&SpeciesSettings.id(s.stain).equals(p.getProperty("target"))
                &&s.speciesKey(s.species).equals(p.getProperty("taxon"));
        }catch(Exception e){return false;}
    }
}
