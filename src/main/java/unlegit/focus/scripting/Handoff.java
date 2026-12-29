package unlegit.focus.scripting;
import unlegit.focus.Focus;
import unlegit.focus.core.config.ConfigPaths;
import unlegit.focus.utilities.impl.datatypes.lists.GlueList;

import java.io.File;


// Will he perform when he has money right in front of him?
public class Handoff {


    File directory = new File(ConfigPaths.root(), "scripts");

    public Handoff() {
    }
    Scripts scripts;
    public void start(){
        scripts = new Scripts(getScripts());
        scripts.start();
    }

    // reloads
    public void reload() {
        if (scripts == null) {
            start();
            return;
        }

        scripts.reloadAll(getScripts());
    }

    public GlueList<File> getScripts()  {
        GlueList<File> scripts = new GlueList<>();

        if (!directory.isDirectory() && !directory.mkdirs()) {
            Focus.Logger.systemLog("Could not create the scripts folder at " + directory.getAbsolutePath());
            return scripts;
        }

        File[] files = directory.listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.isFile() &&
                        file.getName().endsWith(".as") // unleshit u can change this iyw
                ) {
                    scripts.add(file);
                }
            }
        }

        

        switch (scripts.size()) {
            case 0:
                Focus.Logger.systemLog("No scripts in " + directory.getAbsolutePath());
                break;
            case 1:
                Focus.Logger.systemLog("Found 1 script in " + directory.getAbsolutePath());
                break;
            default:
                Focus.Logger.systemLog("Found " + scripts.size() + " scripts in " + directory.getAbsolutePath());
        }
        return scripts;
    }


}
