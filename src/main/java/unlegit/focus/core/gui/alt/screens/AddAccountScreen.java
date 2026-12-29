package unlegit.focus.core.gui.alt.screens;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.Session;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.core.gui.alt.comp.Alt;
import unlegit.focus.core.gui.alt.comp.AltRepository;
import unlegit.focus.core.gui.alt.comp.BrowserCookieImport;
import unlegit.focus.core.gui.alt.comp.MicrosoftOAuthTranslation;
import unlegit.focus.core.gui.alt.comp.NetscapeCookie;
import unlegit.focus.core.gui.alt.comp.SessionChanger;
import unlegit.focus.core.gui.alt.comp.SessionIdLogin;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.utilities.impl.client.ClipboardUtils;

import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class AddAccountScreen extends GuiScreen {

    private static final String NOTIFICATION = "Alt Manager";
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;

    private static final int ID_DONE = 0;
    private static final int ID_CANCEL = 1;
    private static final int ID_CLIPBOARD = 3;
    private static final int ID_OPEN_LINK = 4;
    private static final int ID_COPY_LINK = 5;
    private static final int ID_SELECT_COOKIE = 6;

    private final GuiScreen parent;
    private final AccountType type;

    private GuiTextField nameField;
    private GuiTextField cookieField;
    private GuiTextField tokenField;

    private String status = "";
    private boolean statusError;
    private boolean busy;
    private volatile boolean picking;
    private String cookiePath = "";

    public enum AccountType {
        BROWSER("Browser"),
        COOKIE("Cookie file"),
        TOKEN("Token / Session"),
        CRACKED("Cracked");

        final String label;

        AccountType(String label) {
            this.label = label;
        }
    }

    public AddAccountScreen(GuiScreen parent) {
        this(parent, AccountType.BROWSER);
    }

    public AddAccountScreen(GuiScreen parent, AccountType type) {
        this.parent = parent;
        this.type = type;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();

        int fieldW = 120;
        int fieldX = width / 2 - fieldW / 2;
        int base = height / 2;

        nameField = new GuiTextField(13, fontRendererObj, fieldX, base - 50, fieldW, 20);
        nameField.setMaxStringLength(16);
        cookieField = new GuiTextField(14, fontRendererObj, fieldX, base - 50, fieldW, 20);
        cookieField.setMaxStringLength(512);
        tokenField = new GuiTextField(15, fontRendererObj, fieldX, base - 50, fieldW, 20);
        tokenField.setMaxStringLength(4096);
        cookieField.setText(cookiePath);

        switch (type) {
            case CRACKED:
                nameField.setFocused(true);
                buttonList.add(new GuiButton(ID_DONE, fieldX, base - 20, fieldW, 20, "Login (Cracked)"));
                buttonList.add(new GuiButton(ID_CANCEL, fieldX, base + 6, fieldW, 20, "Back"));
                break;
            case TOKEN:
                tokenField.setFocused(true);
                buttonList.add(new GuiButton(ID_CLIPBOARD, fieldX, base - 26, fieldW, 20, "Clipboard Import"));
                buttonList.add(new GuiButton(ID_DONE, fieldX, base + 2, fieldW, 20, "Login"));
                buttonList.add(new GuiButton(ID_CANCEL, fieldX, base + 26, fieldW, 20, "Back"));
                break;
            case BROWSER:
                buttonList.add(new GuiButton(ID_OPEN_LINK, fieldX, base - 50, fieldW, 20, "Open Link in Browser"));
                buttonList.add(new GuiButton(ID_COPY_LINK, fieldX, base - 26, fieldW, 20, "Copy Link to Clipboard"));
                buttonList.add(new GuiButton(ID_CANCEL, fieldX, base + 6, fieldW, 20, "Back"));
                break;
            case COOKIE:
                cookieField.setFocused(true);
                buttonList.add(new GuiButton(ID_SELECT_COOKIE, fieldX, base - 26, fieldW, 20, "Select..."));
                buttonList.add(new GuiButton(ID_DONE, fieldX, base + 2, fieldW, 20, "Login"));
                buttonList.add(new GuiButton(ID_CANCEL, fieldX, base + 26, fieldW, 20, "Back"));
                break;
        }

        super.initGui();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        int cx = width / 2;
        int base = height / 2;

        switch (type) {
            case TOKEN:
                drawCenteredString(fontRendererObj, "Access / Refresh / Session token", cx, base - 65, 0xFFFFFF);
                tokenField.drawTextBox();
                break;
            case BROWSER:
                drawCenteredString(fontRendererObj, "Microsoft Browser", cx, base - 65, 0xFFFFFF);
                break;
            case COOKIE:
                drawCenteredString(fontRendererObj, "Netscape cookie export (.txt or .zip)", cx, base - 77, 0xFFFFFF);
                drawCenteredString(fontRendererObj, "Cookies load into an incognito window first", cx, base - 65, 0xFFFFFF);
                cookieField.drawTextBox();
                break;
            case CRACKED:
                drawCenteredString(fontRendererObj, "Username", cx, base - 65, 0xFFFFFF);
                nameField.drawTextBox();
                break;
        }

        if (!status.isEmpty()) {
            String shown = fontRendererObj.trimStringToWidth(status, width - 40);
            drawCenteredString(fontRendererObj, shown, cx, base + 54, statusError ? RED : GREEN);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled || busy) {
            return;
        }

        switch (button.id) {
            case ID_DONE:
                doDone();
                break;
            case ID_CANCEL:
                mc.displayGuiScreen(parent);
                break;
            case ID_OPEN_LINK:
                doBrowserLogin(true);
                break;
            case ID_COPY_LINK:
                doBrowserLogin(false);
                break;
            case ID_SELECT_COOKIE:
                pickCookieFile();
                break;
            case ID_CLIPBOARD:
                String clip = ClipboardUtils.getText().trim();

                if (!clip.isEmpty()) {
                    tokenField.setText(clip);
                }
                break;
        }
    }

    private void setStatus(String message, boolean error) {
        status = message;
        statusError = error;
    }

    private void notifyStatus(String message, boolean error) {
        setStatus(message, error);
        NotificationComponent.pop(NOTIFICATION, message);
    }

    private void completeAdd(Alt alt) {
        AltRepository.get().addAlt(alt);

        if (parent instanceof AltManagerScreen) {
            ((AltManagerScreen) parent).loginAddedAlt(alt);
        } else if (alt.type == Alt.Type.CRACKED) {
            SessionChanger.getInstance().setUserOffline(alt.username);
            mc.setSession(new Session(alt.username, alt.username, "0", "legacy"));
            NotificationComponent.pop(NOTIFICATION, "Logged in as " + alt.username);
        } else {
            mc.setSession(new Session(alt.username, alt.uuid, alt.token, "microsoft"));
            NotificationComponent.pop(NOTIFICATION, "Logged in as " + alt.username);
        }

        mc.displayGuiScreen(parent);
    }

    private void doBrowserLogin(boolean open) {
        if (busy) {
            return;
        }

        busy = true;
        setStatus("Awaiting Microsoft login...", false);

        String url = "https://login.live.com/oauth20_authorize.srf?client_id=9fbc7315-7200-4b2b-a655-bb38c865da17"
                + "&response_type=code&redirect_uri=http://localhost:8247"
                + "&scope=XboxLive.signin%20offline_access";

        if (open) {
            MicrosoftOAuthTranslation.getRefreshToken(this::handleRefreshResult);
        } else {
            MicrosoftOAuthTranslation.awaitBrowserCallback(this::handleRefreshResult);

            if (ClipboardUtils.copyText(url)) {
                setStatus("Link copied to clipboard", false);
            } else {
                setStatus("Copy failed", true);
            }

            busy = false;
        }
    }

    private void handleRefreshResult(String refreshToken) {
        mc.addScheduledTask(() -> {
            if (refreshToken == null) {
                notifyStatus("Failed to get refresh token", true);
                busy = false;
                return;
            }

            new Thread(() -> {
                try {
                    MicrosoftOAuthTranslation.LoginData data = MicrosoftOAuthTranslation.login(refreshToken);

                    mc.addScheduledTask(() -> {
                        if (data.isGood()) {
                            Alt alt = new Alt(data.username, data.uuid, data.mcToken, Alt.Type.MICROSOFT);
                            alt.refreshToken = data.newRefreshToken != null ? data.newRefreshToken : refreshToken;
                            completeAdd(alt);
                        } else {
                            notifyStatus("Microsoft auth failed", true);
                        }

                        busy = false;
                    });
                } catch (Exception e) {
                    e.printStackTrace();

                    mc.addScheduledTask(() -> {
                        notifyStatus("Microsoft auth failed", true);
                        busy = false;
                    });
                }
            }, "Browser-Auth").start();
        });
    }

    private void pickCookieFile() {
        if (picking) {
            return;
        }

        picking = true;
        setStatus("Choose a file in the dialog...", false);

        Thread thread = new Thread(() -> {
            final AtomicReference<File> selected = new AtomicReference<>();
            final AtomicReference<String> failure = new AtomicReference<>();

            try {
                SwingUtilities.invokeAndWait(() -> {
                    JFrame owner = null;

                    try {
                        try {
                            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                        } catch (Exception ignored) {
                        }

                        owner = new JFrame();
                        owner.setUndecorated(true);
                        owner.setAlwaysOnTop(true);
                        owner.setSize(1, 1);
                        owner.setLocationRelativeTo(null);
                        owner.setVisible(true);
                        owner.toFront();

                        File home = new File(System.getProperty("user.home", "."));
                        File downloads = new File(home, "Downloads");

                        JFileChooser chooser = new JFileChooser(downloads.isDirectory() ? downloads : home);
                        chooser.setDialogTitle("Select cookie file");
                        chooser.setAcceptAllFileFilterUsed(false);
                        chooser.setFileFilter(new FileNameExtensionFilter("Cookie files (*.txt, *.zip)", "txt", "zip"));

                        if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
                            selected.set(chooser.getSelectedFile());
                        }
                    } catch (Throwable e) {
                        failure.set("Could not open file picker");
                    } finally {
                        if (owner != null) {
                            owner.dispose();
                        }
                    }
                });
            } catch (Throwable e) {
                failure.set("Could not open file picker");
            }

            mc.addScheduledTask(() -> {
                picking = false;

                File file = selected.get();

                if (file != null) {
                    cookiePath = file.getAbsolutePath();
                    cookieField.setText(cookiePath);
                    setStatus("", false);
                } else if (failure.get() != null) {
                    setStatus(failure.get(), true);
                } else {
                    setStatus("", false);
                }
            });
        }, "Cookie-Picker");

        thread.setDaemon(true);
        thread.start();
    }

    private void doDone() {
        if (busy) {
            return;
        }

        switch (type) {
            case BROWSER:
                doBrowserLogin(true);
                break;

            case TOKEN:
                String raw = tokenField.getText().trim();

                if (raw.isEmpty()) {
                    notifyStatus("Enter a token", true);
                    return;
                }

                busy = true;
                setStatus("Authenticating token...", false);

                new Thread(() -> {
                    try {
                        if (MicrosoftOAuthTranslation.isRefreshToken(raw)) {
                            MicrosoftOAuthTranslation.LoginData data = MicrosoftOAuthTranslation.login(raw);

                            mc.addScheduledTask(() -> {
                                if (data.isGood()) {
                                    Alt alt = new Alt(data.username, data.uuid, data.mcToken, Alt.Type.TOKEN);
                                    alt.refreshToken = data.newRefreshToken != null ? data.newRefreshToken : raw;
                                    busy = false;
                                    completeAdd(alt);
                                } else {
                                    notifyStatus("Invalid refresh token", true);
                                }

                                busy = false;
                            });
                        } else {
                            SessionIdLogin.LoginResult res = SessionIdLogin.login(raw);

                            mc.addScheduledTask(() -> {
                                Alt alt = new Alt(res.name, res.uuid, res.mcAccessToken, Alt.Type.SESSION);
                                busy = false;
                                completeAdd(alt);
                            });
                        }
                    } catch (Exception e) {
                        e.printStackTrace();

                        mc.addScheduledTask(() -> {
                            notifyStatus("Token auth failed", true);
                            busy = false;
                        });
                    }
                }, "Token-Auth").start();
                break;

            case COOKIE:
                String path = cookieField.getText().trim();

                if (path.isEmpty()) {
                    notifyStatus("Select a cookie file", true);
                    return;
                }

                File file = new File(path);

                if (!file.isFile()) {
                    notifyStatus("File not found", true);
                    return;
                }

                busy = true;
                setStatus("Importing cookies...", false);
                MicrosoftOAuthTranslation.awaitBrowserCallback(this::handleRefreshResult);

                new Thread(() -> {
                    String error;

                    try {
                        List<NetscapeCookie> cookies = NetscapeCookie.read(file);

                        if (cookies.isEmpty()) {
                            error = "No Microsoft cookies found in file";
                        } else {
                            error = BrowserCookieImport.openInIncognito(cookies,
                                    MicrosoftOAuthTranslation.browserLoginUrl());
                        }
                    } catch (IOException e) {
                        error = "Could not read cookie file";
                    }

                    String failure = error;

                    mc.addScheduledTask(() -> {
                        if (failure != null) {
                            notifyStatus(failure, true);
                            busy = false;
                        } else {
                            notifyStatus("Cookies imported, finish the login in your browser", false);
                        }
                    });
                }, "Cookie-Import").start();
                break;

            case CRACKED:
                String uname = nameField.getText().trim();

                if (uname.isEmpty()) {
                    notifyStatus("Enter a username", true);
                    return;
                }

                completeAdd(new Alt(uname, Alt.Type.CRACKED));
                break;
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (type == AccountType.TOKEN) {
            tokenField.mouseClicked(mouseX, mouseY, mouseButton);
        } else if (type == AccountType.CRACKED) {
            nameField.mouseClicked(mouseX, mouseY, mouseButton);
        } else if (type == AccountType.COOKIE) {
            cookieField.mouseClicked(mouseX, mouseY, mouseButton);
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }

        if (keyCode == Keyboard.KEY_RETURN) {
            doDone();
            return;
        }

        if (type == AccountType.TOKEN) {
            tokenField.textboxKeyTyped(typedChar, keyCode);
        } else if (type == AccountType.CRACKED) {
            nameField.textboxKeyTyped(typedChar, keyCode);
        } else if (type == AccountType.COOKIE) {
            cookieField.textboxKeyTyped(typedChar, keyCode);
            cookiePath = cookieField.getText();
        }

        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void updateScreen() {
        if (type == AccountType.TOKEN) {
            tokenField.updateCursorCounter();
        } else if (type == AccountType.CRACKED) {
            nameField.updateCursorCounter();
        } else if (type == AccountType.COOKIE) {
            cookieField.updateCursorCounter();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
