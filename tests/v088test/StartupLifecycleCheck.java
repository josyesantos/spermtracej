package spermtracej.v088test;

import ij.IJ;
import ij.ImageJ;
import ij.Menus;
import ij.Prefs;
import ij.gui.Toolbar;
import java.awt.Frame;
import java.awt.Menu;
import java.awt.MenuItem;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;

/** Runs with ij.jar and this test on the classpath. ImageJ discovers the subject JAR in plugins/. */
public final class StartupLifecycleCheck {
    static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
    static List<Frame> consoles(){
        List<Frame> frames=new ArrayList<>();
        for(Frame frame:Frame.getFrames())if(frame.isDisplayable()&&frame.getTitle().startsWith("SpermTraceJ  ·  "))frames.add(frame);
        return frames;
    }
    static void flush()throws Exception{SwingUtilities.invokeAndWait(()->{});}
    static void await(BooleanSupplier condition,String detail)throws Exception{
        long until=System.nanoTime()+8_000_000_000L;
        do{
            flush();
            if(condition.getAsBoolean())return;
            Thread.sleep(30);
        }while(System.nanoTime()<until);
        throw new AssertionError(detail);
    }
    static void calmStartup()throws Exception{
        await(()->Thread.getAllStackTraces().keySet().stream().noneMatch(t->t.getName().endsWith("StartupRunner")),"startup runner ended");
        Thread.sleep(650);flush();
    }
    static void findEntries(Menu menu,List<MenuItem> items){
        for(int i=0;i<menu.getItemCount();i++){
            MenuItem item=menu.getItem(i);
            if(item==null)continue;
            if(item instanceof Menu)findEntries((Menu)item,items);
            else if(item.getLabel().equals("SpermTraceJ"))items.add(item);
        }
    }
    static MenuItem command(ImageJ host){
        Menu plugins=null;
        for(int i=0;i<host.getMenuBar().getMenuCount();i++){
            Menu item=host.getMenuBar().getMenu(i);
            if("Plugins".equals(item.getLabel()))plugins=item;
        }
        check(plugins!=null,"Plugins menu exists");
        List<MenuItem> found=new ArrayList<>();
        findEntries(plugins,found);
        check(found.size()==1&&found.get(0).getParent()==plugins,"exactly one direct Plugins > SpermTraceJ item");
        return found.get(0);
    }
    static void open(MenuItem menu)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            ActionEvent event=new ActionEvent(menu,ActionEvent.ACTION_PERFORMED,menu.getActionCommand());
            for(ActionListener action:menu.getActionListeners())action.actionPerformed(event);
        });
    }
    static void close(Frame frame)throws Exception{
        SwingUtilities.invokeAndWait(()->frame.dispatchEvent(new WindowEvent(frame,WindowEvent.WINDOW_CLOSING)));
        await(()->!frame.isVisible(),"closing hides the console");
    }
    static List<String> restoredTools(){
        List<String> tools=new ArrayList<>();
        for(int i=0;i<7;i++){
            String name=Prefs.get("toolbar.tool0"+i,"");
            if(!name.isEmpty())tools.add(name);
        }
        return tools;
    }
    public static void verify(ImageJ host,String mode)throws Exception{
        verify(host,mode,null);
    }
    private static void verify(ImageJ host,String mode,String version)throws Exception{
        host.exitWhenQuitting(false);
        MenuItem menu=command(host);
        calmStartup();
        System.out.println("Host ImageJ "+IJ.getFullVersion()+" using "+System.getProperty("java.version"));
        System.out.println("Mode="+mode+" consoleCount="+consoles().size()+" savedTools="+restoredTools()
            +" command="+Menus.getCommands().get("SpermTraceJ"));
        if("baseline-restored".equals(mode)){
            check(consoles().size()==1&&consoles().get(0).isVisible(),"reproduced legacy unsolicited window");
            System.out.println("REPRODUCED console visible before any explicit command");
        }else{
            check(consoles().isEmpty(),"startup must not create the console");
            if(mode.startsWith("guard-")||mode.startsWith("candidate")){
                check(Toolbar.getInstance().getToolId("SpermTraceJ")==-1
                    &&Toolbar.getInstance().getToolId("SpermTraceJ Click Tool")==-1,
                    "startup must not install the measurement tool");
                check(!Files.exists(Paths.get(System.getProperty("user.home"),".sperm-morphometry","recovery.morfstate")),
                    "startup writes no recovery state");
            }
            if("guard-autorun".equals(mode))
                check(Toolbar.getForegroundColor().equals(new java.awt.Color(13,17,19)),"startup macro actually ran");
            if(!"silent".equals(mode)&&!"guard-autorun".equals(mode)){
                open(menu);
                if(mode.startsWith("candidate")){open(menu);open(menu);}
                await(()->consoles().size()==1&&consoles().get(0).isVisible(),"menu opened one visible console");
                Frame first=consoles().get(0);
                if(version!=null){
                    check(first.getTitle().equals("SpermTraceJ  ·  "+version),"short version in console title");
                }
                String toolName=mode.startsWith("candidate")?"SpermTraceJ Click Tool":"SpermTraceJ";
                int firstTool=Toolbar.getInstance().getToolId(toolName);
                check(firstTool>=0&&Toolbar.getToolId()==firstTool&&Toolbar.getPlugInTool()!=null,
                    "measurement toolbar active: registered="+firstTool+" selected="+Toolbar.getToolId()
                    +" tool="+Toolbar.getPlugInTool());
                if(mode.startsWith("candidate")){
                    close(first);
                    open(menu);open(menu);
                    await(()->first.isVisible(),"explicit reopen");
                    check(consoles().size()==1&&consoles().get(0)==first&&Toolbar.getToolId()==firstTool,"same console and tool after reopen");
                    System.out.println("PASS explicit open, close and reopen reuse one console and the same toolbar slot");
                }
                if(mode.endsWith("-closed"))close(first);
                System.out.println("PASS explicit menu and toolbar. Console visible immediately before host quit="+first.isVisible());
            }
        }
        host.quit();
        await(()->!host.isDisplayable(),"real ImageJ quit completed");
        check(Files.isRegularFile(Paths.get(Prefs.getPrefsDir(),"IJ_Prefs.txt")),"host persisted its preferences on exit");
        System.out.println("PASS host quit with persisted preferences");
    }
    public static void main(String[] args){
        try{verify(new ImageJ(ImageJ.STANDALONE),args[0],args.length>1?args[1]:null);System.exit(0);}
        catch(Throwable failure){failure.printStackTrace();System.exit(1);}
    }
}
