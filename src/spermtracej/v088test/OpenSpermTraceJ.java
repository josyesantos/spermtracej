package spermtracej.v088test;

import ij.plugin.PlugIn;
import javax.swing.SwingUtilities;

/** The explicit Plugins menu entry, separate from ImageJ's measurement tool. */
public final class OpenSpermTraceJ implements PlugIn {
    @Override public void run(String arg){requestOpen();}

    static void requestOpen(){
        // ImageJ invokes a same-name menu command when restoring old toolbar
        // preferences. Check that synchronous call before posting to the EDT.
        for(StackTraceElement caller:Thread.currentThread().getStackTrace()){
            String type=caller.getClassName(),method=caller.getMethodName();
            if(("ij.gui.Toolbar".equals(type)&&"installStartupTools".equals(method))
                ||("ij.macro.StartupRunner".equals(type)&&"run".equals(method))
                ||("ij.plugin.MacroInstaller".equals(type)&&"installStartupMacros".equals(method)))return;
        }
        SwingUtilities.invokeLater(Sperm_Morphometry::openConsole);
    }
}
