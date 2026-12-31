package spermtracej.v088test;

import java.util.*;
import static spermtracej.v088test.ReportCollection.*;
import static spermtracej.v088test.AnalysisPlan.t;

/** Indexes stored metadata only. No image decoding during analysis or navigation. */
final class PhotoReview {
    static String normalized(String path) {
        String value=path.trim().replace('\\','/').replaceAll("/+","/");
        if(value.matches("^[A-Za-z]:/.*") || path.startsWith("\\\\"))value=value.toLowerCase(Locale.ROOT);
        return value;
    }
    static String id(Photo p){return p.source.fingerprint+":"+p.index;}
    static String pair(Photo a,Photo b){
        String x=id(a),y=id(b);
        return x.compareTo(y)<0?x+"|"+y:y+"|"+x;
    }
    static String pixels(Photo p){
        Properties props=p.source.original;
        String prefix="job."+p.index+".";
        String digest=props.getProperty(prefix+"sha256","");
        String w=props.getProperty(prefix+"width",""),h=props.getProperty(prefix+"height","");
        if(!digest.matches("[A-Fa-f0-9]{64}")||!w.matches("[1-9][0-9]*")||!h.matches("[1-9][0-9]*"))return "";
        return w+"x"+h+":"+digest.toLowerCase(Locale.ROOT);
    }
    static String origin(Photo p){
        return p.source+" / "+(p.path.isEmpty()?p.name:p.path)+" ["+p.index+"] · "+p.cells()+"/"+ReportAppearance.count(p.accepted.size(), "célula incluída/aceita", "células incluídas/aceitas", "included/accepted cell", "included/accepted cells");
    }
    static void review(AnalysisPlan plan){
        Map<String,List<Photo>> index=new HashMap<>();
        Map<String,Map<Source,Photo>> folders=new LinkedHashMap<>();
        for(Photo p:plan.selection.keySet()){
            String digest=pixels(p),path=normalized(p.path),name=p.name.toLowerCase(Locale.ROOT);
            Set<Photo> candidates=new LinkedHashSet<>();
            for(String key:Arrays.asList(digest.isEmpty()?"":"H"+digest,p.embeddedSignature.isEmpty()?"":"E"+p.embeddedSignature,path.isEmpty()?"":"P"+path,name.isEmpty()?"":"N"+name)){
                if(key.isEmpty())continue;
                List<Photo> group=index.computeIfAbsent(key,k->new ArrayList<>());
                candidates.addAll(group);group.add(p);
            }
            for(Photo other:candidates){
                if(p.source==other.source)continue;
                String prior=pixels(other);
                if(!digest.isEmpty()&&!prior.isEmpty()&&!digest.equals(prior))continue;
                boolean confirmed=!digest.isEmpty()&&digest.equals(prior);
                String criterion=confirmed?t("Pixels RGB e dimensões idênticos (SHA-256)","Identical RGB pixels and dimensions (SHA-256)"):
                    !p.embeddedSignature.isEmpty()&&p.embeddedSignature.equals(other.embeddedSignature)?t("Possível repetição · tamanho e CRC da imagem arquivada","Possible repeat · archived image size and CRC"):
                    path.equals(normalized(other.path))&&!path.isEmpty()?t("Possível repetição · caminho original","Possible repeat · original path"):
                    t("Possível repetição · nome coincidente","Possible repeat · matching filename");
                String key=pair(p,other);
                boolean intentional=plan.data.intentional.contains(key);
                String message=(intentional?t("Repetição intencional registrada · ","Intentional repeat recorded · "):"")+criterion+" · "+origin(other)+" ↔ "+origin(p);
                for(Photo item:new Photo[]{other,p}){
                    AnalysisPlan.Issue issue=new AnalysisPlan.Issue(item,null,message,false);
                    plan.issues.add(issue);plan.repeatKeys.put(issue,key);
                }
                if(confirmed)plan.confirmedPairs++;
            }
            String dir=normalized(p.directory);
            if(!dir.isEmpty())folders.computeIfAbsent(dir,k->new LinkedHashMap<>()).putIfAbsent(p.source,p);
        }
        for(Map.Entry<String,Map<Source,Photo>> folder:folders.entrySet())if(folder.getValue().size()>1){
            String message=t("Diretório original coincidente · ","Shared original directory · ")+folder.getKey()+" · "+folder.getValue().keySet();
            for(Photo p:folder.getValue().values())plan.issue(p,null,message,false);
        }
    }
}
