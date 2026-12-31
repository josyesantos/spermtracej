package spermtracej.v088test;

import ij.ImagePlus;
import ij.measure.Calibration;
import java.util.Properties;
import java.util.UUID;
import static spermtracej.v088test.PortableProjects.t;

/** One conservative resolution for live images, archives and exports. */
enum ReportCalibration {
    INDIVIDUAL("Individual","Individual"), BATCH("Compartilhada pelo lote","Shared by batch"),
    LEGACY("Recuperada de projeto legado","Recovered from legacy project"),
    CONFLICT("Conflitante","Conflicting"), MISSING("Sem calibração","No calibration");

    final String pt,en;
    ReportCalibration(String pt,String en){this.pt=pt;this.en=en;}
    String label(boolean english){return english?en:pt;}
    private static final double RELATIVE_TOLERANCE=1e-6;

    static boolean matches(double a,double b){
        return ReportStats.valid(a)&&ReportStats.valid(b)
            &&Math.abs(a-b)<=RELATIVE_TOLERANCE*Math.max(a,b);
    }

    static final class Evidence {
        final double x,y;
        final String unit,yUnit;
        Evidence(double x,double y,String unit){this(x,y,unit,unit);}
        Evidence(double x,double y,String unit,String yUnit){this.x=x;this.y=y;this.unit=unit;this.yUnit=yUnit;}
        static Evidence of(Calibration cal){
            return cal==null?null:new Evidence(cal.pixelWidth,cal.pixelHeight,
                cal.getXUnit(),cal.getYUnit());
        }
        boolean physical(){return micrometres(unit)&&micrometres(yUnit);}
        private static boolean micrometres(String value){
            return "µm".equals(value)||"μm".equals(value)||"um".equals(value)||"micron".equals(value);
        }
        boolean neutral(){return ("pixel".equals(unit)||"pixels".equals(unit))&&unit.equals(yUnit)&&x==1&&y==1;}
        boolean agrees(double value){return physical()&&matches(x,value)&&matches(y,value);}
        String detail(){return x+" × "+y+" "+unit+(unit.equals(yUnit)?"":" / "+yUnit);}
        void applyTo(Calibration cal){cal.pixelWidth=x;cal.pixelHeight=y;cal.setUnit(unit);cal.setYUnit(yUnit);}
    }

    /** Optional record tied to one manifest slot and one explicit confirmation. */
    static final class ImageScope {
        final String imageId,confirmationId,value;
        final boolean wellFormed;

        private ImageScope(String imageId,String confirmationId,String value,boolean wellFormed){
            this.imageId=imageId;this.confirmationId=confirmationId;this.value=value;this.wellFormed=wellFormed;
        }

        static ImageScope confirm(ImageScope old,double scale){
            String identity=old!=null&&old.wellFormed?old.imageId:UUID.randomUUID().toString();
            String revision=UUID.randomUUID().toString();
            return new ImageScope(identity,revision,"v1|"+identity+"|"+revision+"|"+Double.toHexString(scale)+"|um/px",true);
        }

        private static boolean uuid(String value){
            if(value==null)return false;
            try{return UUID.fromString(value).toString().equals(value);}
            catch(IllegalArgumentException invalid){return false;}
        }

        static ImageScope read(Properties p,String key){
            String prefix=key+"calibration.";
            String record=p.getProperty(prefix+"imageScope");
            String image=p.getProperty(prefix+"imageId"),confirmation=p.getProperty(prefix+"confirmationId");
            if(record==null&&image==null&&confirmation==null)return null;
            String[] fields=record==null?new String[0]:record.split("\\|",-1);
            String slot=key.startsWith("job.")&&key.endsWith(".")?key.substring(4,key.length()-1):"";
            boolean valid=fields.length==6&&"v1".equals(fields[0])&&uuid(image)&&uuid(confirmation)
                    &&image.equals(fields[1])&&confirmation.equals(fields[2])&&"um/px".equals(fields[4])
                    &&slot.equals(fields[5]);
            if(!valid)return new ImageScope(image,confirmation,record,false);
            return new ImageScope(image,confirmation,record.substring(0,record.lastIndexOf('|')),true);
        }

        void write(Properties p,String key,int index){
            String prefix=key+"calibration.";
            if(imageId!=null)p.setProperty(prefix+"imageId",imageId);
            if(confirmationId!=null)p.setProperty(prefix+"confirmationId",confirmationId);
            if(value!=null)p.setProperty(prefix+"imageScope",wellFormed?value+"|"+index:
                    value.startsWith("invalid|")?value:"invalid|"+value);
        }

        boolean attached(Double individual){
            return wellFormed&&individual!=null&&ReportStats.valid(individual)&&
                    value.equals("v1|"+imageId+"|"+confirmationId+"|"+Double.toHexString(individual)+"|um/px");
        }
    }

    static final class Decision {
        final ReportCalibration origin;
        final double scale;
        final Double individual,batch;
        final Evidence metadata,image;
        final String reasonPt,reasonEn;
        final boolean individualScope;
        Decision(ReportCalibration origin,double scale,Double individual,Double batch,Evidence metadata,
                 Evidence image,String pt,String en){
            this(origin,scale,individual,batch,metadata,image,pt,en,false);
        }
        Decision(ReportCalibration origin,double scale,Double individual,Double batch,Evidence metadata,
                 Evidence image,String pt,String en,boolean scope){
            this.individualScope=scope;
            this.origin=origin;this.scale=scale;this.individual=individual;this.batch=batch;
            this.metadata=metadata;this.image=image;reasonPt=pt;reasonEn=en;
        }
        boolean valid(){return ReportStats.valid(scale);}
        String unit(){return valid()?"µm":"px";}
        String detail(){
            java.util.StringJoiner details=new java.util.StringJoiner(" | ").add(labelForUi());
            if(valid())details.add(scaleText(scale));
            if(individual!=null&&(origin!=INDIVIDUAL||!matches(individual,scale)))
                details.add(t("Individual: ","Individual: ")+scaleText(individual));
            if(batch!=null&&(origin!=BATCH||!matches(batch,scale)))
                details.add((individualScope?t("Lote excluído: ","Batch excluded: "):t("Lote aplicável: ","Applicable batch: "))+scaleText(batch));
            if(!reasonPt.isEmpty())details.add(t(reasonPt,reasonEn));
            if(origin==CONFLICT){
                if(metadata!=null)details.add(t("Metadados: ","Metadata: ")+metadata.detail());
                if(image!=null)details.add(t("Imagem/TIFF: ","Image/TIFF: ")+image.detail());
            }
            return details.toString();
        }
        String labelForUi(){return sourceLabel(UiText.english);}
        String sourceLabel(boolean english){
            return origin.label(english)+(individualScope?(english?" (individual exception)":" (exceção individual)"):"");
        }
        private static String scaleText(Double value){return value+" µm/px";}
        Calibration calibration(){
            Calibration cal=new Calibration();
            if(valid()){cal.pixelWidth=scale;cal.pixelHeight=scale;cal.setUnit("µm");}
            return cal;
        }
    }

    static boolean applies(boolean enabled,int width,int height,int refW,int refH){
        return enabled&&width>0&&height>0&&width==refW&&height==refH;
    }

    static Decision decide(Double individual,Double batch,Evidence metadata,Evidence image,double manual,
                           boolean manualPresent){
        ReportCalibration source=individual!=null?INDIVIDUAL:batch!=null?BATCH:MISSING;
        Double value=individual!=null?individual:batch;
        if(value==null&&metadata!=null&&metadata.agrees(manual)){
            source=LEGACY;value=metadata.x;
        }
        if(value==null){
            if((metadata!=null&&!metadata.neutral()&&!metadata.agrees(metadata.x))
                    ||(image!=null&&!image.neutral()&&!image.agrees(image.x))||manualPresent)
                return new Decision(CONFLICT,Double.NaN,individual,batch,metadata,image,
                        "Evidência de calibração inválida ou discordante.","Invalid or inconsistent calibration evidence.");
            return new Decision(MISSING,Double.NaN,individual,batch,metadata,image,
                    "Confirme a calibração da imagem.","Confirm the image calibration.");
        }
        if(!ReportStats.valid(value)||(batch!=null&&!matches(value,batch)))
            return new Decision(CONFLICT,Double.NaN,individual,batch,metadata,image,
                    "Escalas inválidas ou discordantes.","Invalid or conflicting scales.");
        if((metadata!=null&&!metadata.agrees(value)&&!(individual==null&&metadata.neutral()))
                ||(image!=null&&!image.neutral()&&!image.agrees(value))
                ||(manualPresent&&!matches(value,manual)))
            return new Decision(CONFLICT,Double.NaN,individual,batch,metadata,image,
                    "Unidade, dimensões do pixel ou evidência registrada incompatíveis.","Inconsistent units, pixel dimensions or recorded evidence.");
        return new Decision(source,value,individual,batch,metadata,image,"","");
    }

    static Decision scoped(Double individual,Double batch,Evidence metadata,Evidence image,double manual,
                           boolean manualPresent,ImageScope scope){
        Decision individualOnly=scope!=null&&scope.attached(individual)?
                decide(individual,null,metadata,image,manual,manualPresent):null;
        if(individualOnly!=null&&individualOnly.valid())
            return new Decision(INDIVIDUAL,individualOnly.scale,individual,batch,metadata,image,
                    "Exceção individual confirmada","Confirmed individual exception",true);
        Decision normal=decide(individual,batch,metadata,image,manual,manualPresent);
        if(scope==null)return normal;
        return new Decision(normal.origin,normal.scale,individual,batch,metadata,image,
                (normal.reasonPt+" Exceção individual inválida ou desvinculada.").trim(),
                (normal.reasonEn+" Invalid or unbound individual exception.").trim());
    }

    static Double field(Properties p,String key){
        return p.containsKey(key)?ReportStats.number(p,key):null;
    }

    static Evidence manifestEvidence(Properties p,String k){
        Double individual=field(p,k+"confirmed");
        double fallback=individual==null?1:individual;
        double x=p.containsKey(k+"pixelWidth")?ReportStats.number(p,k+"pixelWidth"):fallback;
        double y=p.containsKey(k+"pixelHeight")?ReportStats.number(p,k+"pixelHeight"):x;
        return new Evidence(x,y,p.getProperty(k+"unit",individual==null?"pixel":"µm"));
    }

    static Calibration manifestCalibration(Properties p,String k){
        Calibration calibration=new Calibration();
        manifestEvidence(p,k).applyTo(calibration);
        return calibration;
    }

    static Decision fromManifest(Properties p,String k,Evidence embedded){
        Double individual=field(p,k+"confirmed");
        Evidence metadata=manifestEvidence(p,k);
        double width=ReportStats.number(p,k+"width"),height=ReportStats.number(p,k+"height");
        Double batch=width>0&&height>0&&Boolean.parseBoolean(p.getProperty("same","false"))
                &&width==ReportStats.number(p,"reference.width")&&height==ReportStats.number(p,"reference.height")
                ?field(p,"shared"):null;
        return scoped(individual,batch,metadata,embedded,
                ReportStats.number(p,k+"calibration.um")/ReportStats.number(p,k+"calibration.pixels"),
                p.containsKey(k+"calibration.um")||p.containsKey(k+"calibration.pixels"),ImageScope.read(p,k));
    }

    static Decision forImage(Sperm_Morphometry.Job job,ImagePlus image,Double individual,Double batch,
                             boolean enabled,int width,int height){
        return forJob(job,image,individual,batch,enabled,width,height,job==null?null:job.individualScope);
    }

    static Decision forJob(Sperm_Morphometry.Job job,ImagePlus image,Double individual,Double batch,
                           boolean enabled,int width,int height,ImageScope scope){
        Evidence live=image==null?null:Evidence.of(image.getLocalCalibration());
        Evidence metadata=job==null||job.savedCalibration==null?live:Evidence.of(job.savedCalibration);
        if(job!=null&&job.image==image&&live!=null)metadata=live;
        Evidence embedded=job==null||job.embeddedCalibration==null?live:job.embeddedCalibration;
        double standard=job==null?Double.NaN:job.calibrationUm/job.calibrationPixels;
        boolean known=job!=null&&(!Double.isNaN(job.calibrationUm)||!Double.isNaN(job.calibrationPixels));
        if(individual==null&&job!=null)individual=job.confirmedScale;
        int w=image==null?job.width:image.getWidth(),h=image==null?job.height:image.getHeight();
        return scoped(individual,applies(enabled,w,h,width,height)?batch:null,metadata,embedded,standard,known,scope);
    }
}
