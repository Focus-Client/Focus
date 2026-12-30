package net.minecraft.client.main;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
// opencode launcher isolation
// genius
public class Main
{
    private static final String BOOTSTRAP_CLASS = "net.minecraft.client.main.ClientBootstrap";

    public static void main(String[] args)
    {
        try
        {
            URL[] classpath = buildClasspath();
            URLClassLoader clientLoader = new URLClassLoader(classpath, ClassLoader.getPlatformClassLoader());
            Thread.currentThread().setContextClassLoader(clientLoader);

            Class<?> bootstrap = Class.forName(BOOTSTRAP_CLASS, true, clientLoader);
            Method main = bootstrap.getMethod("main", String[].class);
            main.invoke(null, (Object) args);
        }
        catch (InvocationTargetException exception)
        {
            rethrow(exception.getCause());
        }
        catch (Throwable throwable)
        {
            rethrow(throwable);
        }
    }

    private static URL[] buildClasspath() throws Exception
    {
        Map<String, URL> entries = new LinkedHashMap<String, URL>();

        try
        {
            if (Main.class.getProtectionDomain() != null
                    && Main.class.getProtectionDomain().getCodeSource() != null
                    && Main.class.getProtectionDomain().getCodeSource().getLocation() != null)
            {
                add(entries, Main.class.getProtectionDomain().getCodeSource().getLocation());
            }
        }
        catch (Throwable ignored)
        {
        }

        String classpath = System.getProperty("java.class.path", "");

        for (String entry : classpath.split(Pattern.quote(File.pathSeparator)))
        {
            if (entry.isEmpty())
            {
                continue;
            }

            try
            {
                add(entries, new File(entry).toURI().toURL());
            }
            catch (Throwable ignored)
            {
            }
        }

        return entries.values().toArray(new URL[0]);
    }

    private static void add(Map<String, URL> entries, URL url) throws Exception
    {
        File file = new File(url.toURI());
        String key = file.getCanonicalPath();

        if (!entries.containsKey(key))
        {
            entries.put(key, url);
        }
    }

    private static void rethrow(Throwable throwable)
    {
        if (throwable instanceof RuntimeException)
        {
            throw (RuntimeException) throwable;
        }

        if (throwable instanceof Error)
        {
            throw (Error) throwable;
        }

        throw new RuntimeException(throwable);
    }
}
