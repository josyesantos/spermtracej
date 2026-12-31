package spermtracej.v088test;

import java.util.*;
import static spermtracej.v088test.ReportCollection.*;

/** One read-only, filtered view of the collection. Keys are tuples, never joined labels. */
final class AnalysisPlan {
    enum Unit { CELL, IMAGE, EJACULATE, ANIMAL }
    static final class Settings {
        final List<Integer> factors=new ArrayList<>();
        final Map<Integer,Set<String>> filters=new LinkedHashMap<>();
        Unit unit=Unit.CELL;
        Settings(){}
        Settings(Settings from){
            factors.addAll(from.factors);unit=from.unit;
            for(Map.Entry<Integer,Set<String>> e:from.filters.entrySet())
                filters.put(e.getKey(),new LinkedHashSet<>(e.getValue()));
        }
    }
    static String t(String pt,String en){return UiText.english?en:pt;}
    static String unitName(Unit u){
        return (UiText.english?new String[]{"Cell","Image","Ejaculate","Animal"}:new String[]{"Célula","Imagem","Ejaculado","Animal"})[u.ordinal()];
    }
    static String method(Unit u){
        if(u==Unit.CELL)return t("Medidas individuais válidas por parâmetro.","Valid individual cell measurements per parameter.");
        return t("Média celular por unidade dentro do grupo, seguida do resumo entre unidades.","Mean of cells per unit within each group, then summary across units.");
    }
    static String raw(Photo p,int field){return p.rawValue(field);}
    static String label(int field,String value){
        if(value.isEmpty())return t("Sem informação","Missing");
        if(field==3&&ReportCollection.BASELINE_TREATMENT.equals(value))
            return t("Basal compartilhada · referência dos tratamentos","Shared baseline · treatment reference");
        return field==4?phaseLabel(value):CatalogLabels.display(field,value,UiText.english);
    }
    static String groupName(List<Integer> fields,List<String> values){
        List<String> parts=new ArrayList<>();for(int i=0;i<fields.size();i++)parts.add(label(fields.get(i),values.get(i)));
        return parts.isEmpty()?t("Conjunto filtrado","Filtered collection"):String.join(" × ",parts);
    }
    static final class Issue {
        final Photo photo;final Integer entry;final String detail;final boolean blocking;
        Issue(Photo p,Integer j,String text,boolean block){photo=p;entry=j;detail=text;blocking=block;}
    }
    static final class Count {
        int images,cells;
        final Set<String> animals=new HashSet<>();
        final Set<List<String>> samples=new HashSet<>();
        int units(Unit u){
            switch(u){case IMAGE:return images;case CELL:return cells;case ANIMAL:return animals.size();default:return samples.size();}
        }
        void add(Photo p){
            images++;cells+=p.cells();
            if(p.cells()>0&&!p.value(1).isEmpty()){
                animals.add(p.value(1));
                if(!p.value(6).isEmpty())samples.add(sample(p));
            }
        }
    }
    static String dateKey(Photo p){
        String v=p.value(5);
        for(java.time.format.DateTimeFormatter format:Arrays.asList(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE,
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT))){
            try{return java.time.LocalDate.parse(v,format).toString();}catch(java.time.format.DateTimeParseException ignored){}
        }
        return v;
    }
    static List<String> sample(Photo p){return Arrays.asList(p.value(1),dateKey(p),p.value(6));}
    final ReportCollection data;final Settings config;
    final Count total=new Count();
    final Map<List<String>,Count> groups;
    final Map<Photo,List<String>> selection=new LinkedHashMap<>();
    final List<Issue> issues=new ArrayList<>();
    final Set<Source> projects=new HashSet<>();
    final Map<Issue,String> repeatKeys=new IdentityHashMap<>();
    int confirmedPairs;
    int blocked, filtered, filteredCells,validCells;
    int missingScale, invalidEntries,completeCells;
    final Map<String,Integer> phaseRanks=new HashMap<>();
    AnalysisPlan(ReportCollection data,Settings settings,String[] fields){
        this.data=data;config=new Settings(settings);
        int rank=0;for(String phase:data.phaseOrder())phaseRanks.putIfAbsent(phase,rank++);
        for(int i=0;i<phaseIDs.length;i++)phaseRanks.put(phasePrefix+phaseIDs[i],
            Math.min(phaseRanks.get(phasePT[i]),phaseRanks.get(phaseEN[i])));
        groups=new TreeMap<>(this::compare);
        Map<String,Photo> imageKeys=new HashMap<>();
        Map<String,Set<Source>> animalSources=new HashMap<>();
        Map<String,Set<String>> species=new HashMap<>();
        Map<List<String>,Set<String>> dates=new HashMap<>();
        for(Photo p:data.photos()){
            if(!p.eligible())continue;
            boolean match=true;
            for(Map.Entry<Integer,Set<String>> filter:config.filters.entrySet()){
                String v=raw(p,filter.getKey());
                if(!filter.getValue().contains(v)){
                    match=false;
                    if(v.isEmpty())issue(p,null,t("Campo ausente no filtro: ","Missing filter field: ")+fields[filter.getKey()],false);
                }
            }
            if(!match){filtered++;filteredCells+=p.cells();continue;}
            List<String> key=new ArrayList<>();
            for(int field:config.factors){String v=raw(p,field);
                if(field==3&&v.trim().isEmpty()&&p.baselineShared())v=BASELINE_TREATMENT;
                key.add(v);
                if(v.trim().isEmpty())issue(p,null,t("Agrupamento sem ","Missing grouping field: ")+fields[field],p.cells()>0);}
            selection.put(p,key);groups.computeIfAbsent(key,k->new Count()).add(p);total.add(p);projects.add(p.source);
            List<String> absent=new ArrayList<>();
            for(int field:new int[]{1,2,3,4,5,6})if(raw(p,field).trim().isEmpty()&&!config.factors.contains(field)
                    &&!(field==3&&p.baselineShared()))absent.add(fields[field]);
            if(!absent.isEmpty())issue(p,null,t("Metadados sem valor: ","Unassigned metadata: ")+String.join(", ",absent),false);
            if(p.cells()==0)continue;
            if(!p.key.isEmpty()&&imageKeys.putIfAbsent(p.source.fingerprint+"/"+p.key,p)!=null)issue(p,null,t("Possível duplicata de imagem incluída: ","Possible duplicate included image: ")+p.source+" / "+imageKeys.get(p.source.fingerprint+"/"+p.key).name,true);
            boolean animalUnit=config.unit==Unit.ANIMAL||config.unit==Unit.EJACULATE;
            String animal=p.value(1),ej=p.value(6);
            if(animalUnit&&animal.trim().isEmpty())issue(p,null,t("Animal ausente para a unidade selecionada.","Missing animal for selected unit."),true);
            if(config.unit==Unit.EJACULATE&&ej.trim().isEmpty())issue(p,null,t("Ejaculado ausente para a unidade selecionada.","Missing ejaculate for selected unit."),true);
            if(!animal.isEmpty())animalSources.computeIfAbsent(animal,k->new HashSet<>()).add(p.source);
            if(!animal.isEmpty()&&!p.value(0).isEmpty())species.computeIfAbsent(animal,k->new HashSet<>()).add(p.value(0));
            if(!ej.isEmpty())dates.computeIfAbsent(Arrays.asList(animal,ej),k->new HashSet<>()).add(dateKey(p));
            boolean calibrated=ReportStats.valid(p.scale);
            if(!calibrated)missingScale++;
            if(!calibrated)issue(p,null,t("Calibração: ","Calibration: ")+p.origin.label(UiText.english),false);
            Set<Integer> ids=new HashSet<>();
            for(Map.Entry<Integer,Integer> e:p.accepted.entrySet()){
                int j=e.getKey();if(p.excluded.contains(j))continue;
                if(!ids.add(e.getValue()))issue(p,j,t("ID de célula repetido; índice da entrada preservado.","Repeated cell ID; entry index retained."),false);
                ReportStats.Cell c=p.measured.get(j);
                if(!calibrated)continue;
                int valid=0;for(int i=0;i<4;i++)if(c!=null&&ReportStats.valid(c.values[i]))valid++;
                if(valid==4)completeCells++;
                if(valid>0)validCells++;
                if(valid<4)invalidEntries++;
                if(valid<4)issue(p,j,p.issues.getOrDefault(j,t("Medidas válidas: ","Valid measurements: ")+valid+"/4"),false);
            }
        }
        for(Source source:projects)if(sourceChanged(source)){
            for(Photo p:selection.keySet())if(p.source==source){
                issue(p,null,t("Origem alterada ou ausente. Reabra a coleção.","Source changed or missing. Reopen collection."),true);break;
            }
        }
        Set<String> reported=new HashSet<>();
        for(Photo p:selection.keySet()){
            if(p.cells()==0)continue;
            String animal=p.value(1);
            if(!animal.isEmpty()&&animalSources.get(animal).size()>1&&reported.add(animal))
                issue(p,null,t("ID animal compartilhado entre projetos. Confira se identifica o mesmo animal: ","Animal ID shared across projects. Verify the same animal: ")+animal,false);
            if((config.unit==Unit.ANIMAL||config.unit==Unit.EJACULATE)&&species.getOrDefault(animal,Collections.emptySet()).size()>1)
                issue(p,null,t("O mesmo ID animal está associado a espécies diferentes.","The same animal ID has different species."),true);
            Set<String> ds=dates.get(Arrays.asList(animal,p.value(6)));
            if(config.unit==Unit.EJACULATE&&ds!=null&&ds.size()>1&&p.value(5).isEmpty())
                issue(p,null,t("Data ausente para ejaculado com datas conflitantes.","Missing date for ejaculate with conflicting dates."),true);
        }
        reviewBaselines();
        PhotoReview.review(this);
        issues.sort((a,b)->Boolean.compare(b.blocking,a.blocking));
    }
    final Map<Photo,Set<String>> baselineTreatments=new LinkedHashMap<>();
    void reviewBaselines(){
        Map<List<String>,Set<String>> treatments=new HashMap<>();
        for(Photo p:selection.keySet()){
            if(p.baselineShared()||p.value(3).trim().isEmpty()||p.cells()==0||p.value(1).trim().isEmpty())continue;
            if(p.value(5).isEmpty()&&p.value(6).isEmpty())continue;
            treatments.computeIfAbsent(sample(p),k->new TreeSet<>()).add(p.value(3));
        }
        for(Photo p:selection.keySet())if(p.baselineShared()){
            if(!p.value(3).trim().isEmpty())issue(p,null,t("Condição basal com Tratamento preenchido. Confira a classificação na Coleção.","Baseline has an assigned treatment. Review its classification in Collection."),true);
            baselineTreatments.put(p,treatments.getOrDefault(sample(p),Collections.emptySet()));
        }
    }
    static boolean sourceChanged(Source s){return s.file==null||!s.file.isFile()||s.file.length()!=s.size||s.file.lastModified()!=s.modified;}
    void issue(Photo p,Integer j,String text,boolean block){issues.add(new Issue(p,j,text,block));if(block)blocked++;}
    int compare(List<String> a,List<String> b){
        for(int i=0;i<a.size();i++){
            String x=a.get(i),y=b.get(i);if(x.equals(y))continue;
            if(x.isEmpty()||y.isEmpty())return x.isEmpty()?1:-1;
            if(config.factors.get(i)==4){
                int c=Integer.compare(phaseRanks.getOrDefault(x,Integer.MAX_VALUE),phaseRanks.getOrDefault(y,Integer.MAX_VALUE));if(c!=0)return c;
            }
            if(config.factors.get(i)==3){
                boolean xb=BASELINE_TREATMENT.equals(x),yb=BASELINE_TREATMENT.equals(y);
                if(xb!=yb)return xb?-1:1;
            }
            int c=Sperm_Morphometry.compareNaturalNames(x,y);return c!=0?c:x.compareTo(y);
        }return 0;
    }
    boolean ready(){return validCells>0&&blocked==0;}
    ReportStats generate(){
        if(!ready())throw new IllegalStateException(t("Confira as pendências e as medidas válidas.","Review issues and valid measurements."));
        ReportStats result=new ReportStats(this::compare);
        Map<List<String>,Map<Object,ReportStats.Summary[]>> units=new HashMap<>();
        for(Map.Entry<Photo,List<String>> e:selection.entrySet()){
            Photo p=e.getKey();List<String> key=e.getValue();
            ReportStats.Group group=result.groups.computeIfAbsent(key,k->new ReportStats.Group());
            group.add(p);result.images++;result.cells+=p.cells();if(!ReportStats.valid(p.scale))result.uncalibrated++;
            for(int i=0;i<fields.length;i++)if(raw(p,i).isEmpty()&&!(i==3&&p.baselineShared()))result.missing[i]++;
            if(config.unit==Unit.CELL)continue;
            Object id=config.unit==Unit.IMAGE?p:config.unit==Unit.ANIMAL?p.value(1):sample(p);
            ReportStats.Summary[] sums=units.computeIfAbsent(key,k->new LinkedHashMap<>()).computeIfAbsent(id,k->ReportStats.summaries());
            for(int j:p.accepted.keySet())if(!p.excluded.contains(j)){
                ReportStats.Cell c=p.measured.get(j);if(c!=null&&ReportStats.valid(p.scale))for(int i=0;i<4;i++)if(ReportStats.valid(c.values[i]))sums[i].add(c.values[i]);
            }
        }
        for(Map.Entry<List<String>,ReportStats.Group> e:result.groups.entrySet()){
            ReportStats.Group g=e.getValue();g.select();
            if(config.unit!=Unit.CELL)for(int i=0;i<4;i++){
                ReportStats.Summary s=new ReportStats.Summary();s.invalid=g.stats[i].invalid;s.uncalibrated=g.stats[i].uncalibrated;
                for(ReportStats.Summary[] values:units.get(e.getKey()).values())if(values[i].n>0)s.add(values[i].mean);
                g.stats[i]=s;
            }
        }return result;
    }
}
