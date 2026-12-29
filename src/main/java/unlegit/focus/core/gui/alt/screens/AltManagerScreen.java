package unlegit.focus.core.gui.alt.screens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.core.gui.GuiClip;
import unlegit.focus.core.gui.alt.comp.Alt;
import unlegit.focus.core.gui.alt.comp.AltRepository;
import unlegit.focus.core.gui.alt.comp.MicrosoftOAuthTranslation;
import unlegit.focus.core.gui.alt.comp.ProfileService;
import unlegit.focus.core.gui.alt.comp.SessionChanger;
import unlegit.focus.core.gui.alt.comp.SessionIdLogin;
import unlegit.focus.core.gui.alt.screens.AddAccountScreen.AccountType;
import unlegit.focus.core.gui.main.MainMenuScreen;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// 50/50 AI and me, I made layout and some of the logic, AI made the rest because I was too lazy to do it all. It works good, so I don't care at this point.
// -unlegit
public class AltManagerScreen extends GuiScreen {

    private static final String NOTIFICATION = "Alt Manager";
    private static final int PANEL = 0xB4000000;
    private static final int SELECT = 0x50FFFFFF;
    private static final int HOVER = 0x22FFFFFF;
    private static final int SEP = 0x22FFFFFF;
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;
    private static final int MUTED = 0xFFAAAAAA;
    private static final int ROW_HEIGHT = 26;
    private static final String CLIP_PREFIX = "FOCUSALT|";

    private static final ResourceLocation PLACEHOLDER = new ResourceLocation("textures/entity/steve.png");

    private static final int ID_BROWSER = 0;
    private static final int ID_CRACKED = 2;
    private static final int ID_TOKEN = 3;
    private static final int ID_COOKIE = 4;
    private static final int ID_CANCEL = 5;
    private static final int ID_LOGIN = 6;
    private static final int ID_VIEW = 7;
    private static final int ID_DELETE = 8;

    private enum Validation {
        CHECKING, VALID, INVALID
    }

    private static final Map<Alt, Validation> VALIDATION = new ConcurrentHashMap<>();
    // alts that own a login right now, so a background validation cannot race the login
    private static final Set<Alt> PENDING_LOGIN =
            Collections.newSetFromMap(new ConcurrentHashMap<Alt, Boolean>());
    private static final ExecutorService VALIDATOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Alt-Validation");
        thread.setDaemon(true);
        return thread;
    });

    private final List<Alt> visible = new ArrayList<>();
    private final Set<Alt> selectedAlts = new LinkedHashSet<>();
    private final Map<String, ResourceLocation> headCache = new HashMap<>();
    private final Map<String, Boolean> headLoading = new HashMap<>();

    private Alt pendingSelection;

    private int selectedIndex = -1;
    private int scrollOffset;
    private float scrollAnim;
    private String status = "";
    private boolean statusError;
    private boolean loggingIn;

    private GuiTextField searchField;

    private int listX;
    private int listY;
    private int listW;
    private int listH;

    private long lastClickTime;
    private int lastClickIndex = -1;

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        selectedIndex = -1;
        selectedAlts.clear();
        scrollOffset = 0;
        scrollAnim = 0;

        int bh = 20;
        int row1 = height - 48;
        int row2 = height - 24;
        int xL = width / 2 - 154;
        int xM = width / 2 - 50;
        int xR = width / 2 + 54;

        buttonList.add(new GuiButton(ID_BROWSER, xL, row1, 100, bh, "Microsoft Browser"));
        buttonList.add(new GuiButton(ID_COOKIE, xM, row1, 100, bh, "Cookie"));
        buttonList.add(new GuiButton(ID_CRACKED, xR, row1, 100, bh, "Cracked"));
        buttonList.add(new GuiButton(ID_TOKEN, xL, row2, 100, bh, "Token"));
        buttonList.add(new GuiButton(ID_CANCEL, xM, row2, 100, bh, "Cancel"));

        int tw = 70;
        int gap = 4;
        int total = tw * 3 + gap * 2;
        int tx = width / 2 - total / 2;
        int ty = 34;

        buttonList.add(new GuiButton(ID_LOGIN, tx, ty, tw, bh, "Login"));
        tx += tw + gap;
        buttonList.add(new GuiButton(ID_VIEW, tx, ty, tw, bh, "View"));
        tx += tw + gap;
        buttonList.add(new GuiButton(ID_DELETE, tx, ty, tw, bh, "Delete"));

        searchField = new GuiTextField(0, fontRendererObj, width - 112, 8, 104, 16);
        searchField.setMaxStringLength(64);

        refreshVisible();

        if (pendingSelection != null) {
            int index = visible.indexOf(pendingSelection);

            if (index >= 0) {
                selectedIndex = index;
                selectedAlts.add(pendingSelection);
            }

            pendingSelection = null;
        }

        startValidation();
        super.initGui();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private void refreshVisible() {
        visible.clear();

        String query = searchField != null ? searchField.getText().toLowerCase().trim() : "";

        for (Alt alt : AltRepository.get().getDisplayedAlts()) {
            if (query.isEmpty() || alt.getDisplayName().toLowerCase().contains(query)) {
                visible.add(alt);
            }
        }

        selectedAlts.retainAll(visible);

        if (selectedIndex >= 0 && (selectedIndex >= visible.size() || !selectedAlts.contains(visible.get(selectedIndex)))) {
            selectedIndex = -1;

            for (int i = 0; i < visible.size(); i++) {
                if (selectedAlts.contains(visible.get(i))) {
                    selectedIndex = i;
                    break;
                }
            }
        }
    }

    private void startValidation() {
        final Minecraft client = mc;

        for (Alt alt : AltRepository.get().getDisplayedAlts()) {
            if (PENDING_LOGIN.contains(alt) || VALIDATION.get(alt) == Validation.CHECKING) {
                continue;
            }

            if (alt.hasFreshValidation()) {
                VALIDATION.put(alt, Boolean.TRUE.equals(alt.lastValid) ? Validation.VALID : Validation.INVALID);
                continue;
            }

            VALIDATION.put(alt, Validation.CHECKING);
            VALIDATOR.submit(() -> {
                Validation result = validate(alt);

                client.addScheduledTask(() -> {
                    if (PENDING_LOGIN.contains(alt)) {
                        return;
                    }

                    VALIDATION.put(alt, result);
                    alt.setValidationResult(result == Validation.VALID);
                    AltRepository.get().save();
                });
            });
        }
    }

    private static Validation validate(Alt alt) {
        switch (alt.type) {
            case TOKEN:
            case SESSION:
                if (alt.token == null || alt.token.isEmpty()) {
                    return Validation.INVALID;
                }

                try {
                    SessionIdLogin.LoginResult res = SessionIdLogin.login(alt.token);

                    if (res == null || res.name == null || res.name.isEmpty()) {
                        return Validation.INVALID;
                    }

                    alt.username = res.name;
                    alt.uuid = res.uuid;
                    alt.token = res.mcAccessToken;
                    AltRepository.get().save();
                    return Validation.VALID;
                } catch (Exception e) {
                    return Validation.INVALID;
                }

            case CRACKED:
                return alt.username != null && !alt.username.trim().isEmpty()
                        ? Validation.VALID : Validation.INVALID;

            case LAUNCHER:
                Session launcher = AltRepository.get().getLauncherSession();
                return launcher != null && hasUsableToken(launcher.getToken())
                        ? Validation.VALID : Validation.INVALID;

            case MICROSOFT:
            case BROWSER:
            case COOKIE:
                if (alt.refreshToken == null || alt.refreshToken.isEmpty()) {
                    return Validation.INVALID;
                }

                try {
                    MicrosoftOAuthTranslation.LoginData data = MicrosoftOAuthTranslation.login(alt.refreshToken);

                    if (!data.isGood()) {
                        return Validation.INVALID;
                    }

                    if (data.newRefreshToken != null) {
                        alt.refreshToken = data.newRefreshToken;
                    }
                    if (data.username != null) {
                        alt.username = data.username;
                    }
                    if (data.uuid != null) {
                        alt.uuid = data.uuid;
                    }
                    // keep the token this check just minted so a login does not mint a second one
                    alt.token = data.mcToken;
                    AltRepository.get().save();
                    return Validation.VALID;
                } catch (Exception e) {
                    return Validation.INVALID;
                }

            default:
                return Validation.INVALID;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        for (GuiButton button : buttonList) {
            if (button.id == ID_LOGIN) {
                button.enabled = selectedAlts.size() <= 1;
            }
        }

        drawCenteredString(fontRendererObj, "Account Manager", width / 2, 8, 0xFFFFFF);
        drawCenteredString(fontRendererObj, visible.size() + (visible.size() == 1 ? " account" : " accounts"),
                width / 2, 20, MUTED);

        searchField.drawTextBox();

        listW = Math.min(300, width - 40);
        listX = (width - listW) / 2;
        listY = 58;
        listH = height - listY - 72;

        drawRect(listX - 1, listY - 1, listX + listW + 1, listY + listH + 1, 0x60000000);
        drawRect(listX, listY, listX + listW, listY + listH, PANEL);

        updateScroll();
        GuiClip.begin(listX, listY, listX + listW, listY + listH);

        int first = (int) Math.floor(scrollAnim);
        int shift = (int) ((scrollAnim - first) * ROW_HEIGHT);

        for (int i = 0; i < listH / ROW_HEIGHT + 2; i++) {
            int index = first + i;

            if (index >= visible.size()) {
                break;
            }

            int y = listY + i * ROW_HEIGHT - shift;

            if (y + ROW_HEIGHT < listY) {
                continue;
            }

            Alt alt = visible.get(index);
            boolean selected = selectedAlts.contains(alt);
            boolean hover = mouseX >= listX && mouseX <= listX + listW
                    && mouseY >= Math.max(y, listY) && mouseY <= Math.min(y + ROW_HEIGHT - 1, listY + listH);

            if (selected) {
                drawRect(listX, y, listX + listW, y + ROW_HEIGHT - 1, SELECT);
            } else if (hover) {
                drawRect(listX, y, listX + listW, y + ROW_HEIGHT - 1, HOVER);
            }

            drawRect(listX + 28, y + ROW_HEIGHT - 1, listX + listW - 6, y + ROW_HEIGHT, SEP);

            String uuid = alt.uuid != null && !alt.uuid.isEmpty() ? alt.uuid : alt.username;
            loadHead(uuid);
            drawHead(listX + 5, y + 4, uuid, 18);

            fontRendererObj.drawString(alt.getDisplayName(), listX + 28, y + 3, 0xFFFFFF);

            String meta = AltRepository.get().isSessionAlt(alt)
                    ? "Launcher session"
                    : alt.getTypeLabel() + "  |  " + alt.getRelativeTime() + " by " + alt.addedBy;
            int metaMax = listW - 28 - 70;

            if (fontRendererObj.getStringWidth(meta) > metaMax) {
                meta = fontRendererObj.trimStringToWidth(meta, metaMax) + "...";
            }

            fontRendererObj.drawString(meta, listX + 28, y + 14, MUTED);

            Validation state = VALIDATION.getOrDefault(alt, Validation.CHECKING);
            String statusText;
            int statusColor;

            if (state == Validation.VALID) {
                statusText = "valid";
                statusColor = GREEN;
            } else if (state == Validation.INVALID) {
                statusText = "invalid";
                statusColor = RED;
            } else {
                statusText = "checking";
                statusColor = MUTED;
            }

            fontRendererObj.drawString(statusText,
                    listX + listW - fontRendererObj.getStringWidth(statusText) - 8,
                    y + 9, statusColor);
        }

        GuiClip.end();

        if (visible.isEmpty()) {
            drawCenteredString(fontRendererObj, "No accounts yet", width / 2, listY + listH / 2 - 4, MUTED);
        }

        if (maxScroll() > 0) {
            int trackX = listX + listW - 3;
            int thumbH = Math.max(16, listH * Math.max(1, listH / ROW_HEIGHT) / Math.max(1, visible.size()));
            int thumbY = listY + (int) ((listH - thumbH) * (maxScroll() == 0 ? 0 : scrollAnim / maxScroll()));

            drawRect(trackX, listY, trackX + 3, listY + listH, 0x40000000);
            drawRect(trackX, thumbY, trackX + 3, thumbY + thumbH, 0x80FFFFFF);
        }

        if (!status.isEmpty()) {
            drawCenteredString(fontRendererObj, status, width / 2, height - 60, statusError ? RED : MUTED);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private int maxScroll() {
        return Math.max(0, visible.size() - Math.max(1, listH / ROW_HEIGHT));
    }

    private void updateScroll() {
        scrollOffset = Math.min(maxScroll(), Math.max(0, scrollOffset));

        float diff = scrollOffset - scrollAnim;

        if (Math.abs(diff) < 0.01f) {
            scrollAnim = scrollOffset;
        } else {
            scrollAnim += diff * 0.3f;
        }
    }

    private void loadHead(String key) {
        if (key == null || key.isEmpty() || headCache.containsKey(key) || headLoading.getOrDefault(key, false)) {
            return;
        }

        headLoading.put(key, true);
        headCache.put(key, PLACEHOLDER);

        new Thread(() -> {
            try {
                URI uri = URI.create("https://mc-heads.net/avatar/" + key + "/32");
                URLConnection conn = uri.toURL().openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                BufferedImage img = ImageIO.read(conn.getInputStream());

                if (img != null) {
                    mc.addScheduledTask(() -> {
                        try {
                            DynamicTexture tex = new DynamicTexture(img);
                            ResourceLocation loc = mc.getTextureManager()
                                    .getDynamicTextureLocation("litho-head-" + key, tex);
                            headCache.put(key, loc);
                        } catch (Throwable ignored) {
                            // a bad avatar image must not take the whole game down
                        } finally {
                            headLoading.put(key, false);
                        }
                    });
                } else {
                    headLoading.put(key, false);
                }
            } catch (Exception e) {
                headLoading.put(key, false);
            }
        }, "HeadLoader").start();
    }

    private void drawHead(int x, int y, String key, int size) {
        ResourceLocation loc = headCache.getOrDefault(key, PLACEHOLDER);

        mc.getTextureManager().bindTexture(loc);
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, size, size, size, size);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) {
            return;
        }

        switch (button.id) {
            case ID_LOGIN:
                Alt loginTarget = getSelectedAlt();

                if (loginTarget != null && !loggingIn) {
                    loginAlt(loginTarget);
                }
                break;
            case ID_VIEW:
                if (selectedAlts.size() > 1) {
                    List<Alt> targets = new ArrayList<>();

                    for (Alt alt : visible) {
                        if (selectedAlts.contains(alt)) {
                            targets.add(alt);
                        }
                    }

                    if (!targets.isEmpty()) {
                        mc.displayGuiScreen(new ViewAltScreen(this, targets));
                    }
                } else {
                    Alt viewTarget = getSelectedAlt();

                    if (viewTarget != null) {
                        mc.displayGuiScreen(new ViewAltScreen(this, viewTarget));
                    }
                }
                break;
            case ID_DELETE:
                deleteSelected();
                break;
            case ID_BROWSER:
                mc.displayGuiScreen(new AddAccountScreen(this, AccountType.BROWSER));
                break;
            case ID_CRACKED:
                mc.displayGuiScreen(new AddAccountScreen(this, AccountType.CRACKED));
                break;
            case ID_TOKEN:
                mc.displayGuiScreen(new AddAccountScreen(this, AccountType.TOKEN));
                break;
            case ID_COOKIE:
                mc.displayGuiScreen(new AddAccountScreen(this, AccountType.COOKIE));
                break;
            case ID_CANCEL:
                mc.displayGuiScreen(new MainMenuScreen());
                break;
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        searchField.mouseClicked(mouseX, mouseY, mouseButton);

        if (mouseButton == 0 && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY <= listY + listH) {
            int rel = mouseY - listY + (int) (scrollAnim * ROW_HEIGHT);
            int index = rel / ROW_HEIGHT;

            if (index >= 0 && index < visible.size() && rel % ROW_HEIGHT < ROW_HEIGHT - 1) {
                if (isCtrlKeyDown()) {
                    toggleSelection(index);
                    lastClickIndex = -1;
                } else if (index == lastClickIndex && System.currentTimeMillis() - lastClickTime < 300 && !loggingIn) {
                    selectSingle(index);
                    loginAlt(visible.get(index));
                    lastClickIndex = -1;
                } else {
                    selectSingle(index);
                    lastClickIndex = index;
                    lastClickTime = System.currentTimeMillis();
                }
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private void clearSelection() {
        selectedAlts.clear();
        selectedIndex = -1;
    }

    private void selectSingle(int index) {
        if (index < 0 || index >= visible.size()) {
            clearSelection();
            return;
        }

        selectedAlts.clear();
        selectedAlts.add(visible.get(index));
        selectedIndex = index;
    }

    private void toggleSelection(int index) {
        if (index < 0 || index >= visible.size()) {
            return;
        }

        Alt alt = visible.get(index);

        if (selectedAlts.remove(alt)) {
            if (selectedIndex == index) {
                selectedIndex = -1;

                for (int i = 0; i < visible.size(); i++) {
                    if (selectedAlts.contains(visible.get(i))) {
                        selectedIndex = i;
                        break;
                    }
                }
            }
        } else {
            selectedAlts.add(alt);
            selectedIndex = index;
        }
    }

    private Alt getSelectedAlt() {
        if (selectedAlts.isEmpty()) {
            return null;
        }

        if (selectedIndex >= 0 && selectedIndex < visible.size() && selectedAlts.contains(visible.get(selectedIndex))) {
            return visible.get(selectedIndex);
        }

        for (int i = 0; i < visible.size(); i++) {
            if (selectedAlts.contains(visible.get(i))) {
                selectedIndex = i;
                return visible.get(i);
            }
        }

        return null;
    }

    private void selectAll() {
        clearSelection();

        for (int i = 0; i < visible.size(); i++) {
            selectedAlts.add(visible.get(i));
        }

        selectedIndex = visible.isEmpty() ? -1 : 0;
    }

    private void deleteSelected() {
        if (selectedAlts.isEmpty()) {
            return;
        }

        List<Alt> toRemove = new ArrayList<>(selectedAlts);

        for (Alt alt : toRemove) {
            AltRepository.get().removeAlt(alt);
            VALIDATION.remove(alt);
            PENDING_LOGIN.remove(alt);
        }

        clearSelection();
        refreshVisible();
        setStatus(toRemove.size() == 1 ? "Deleted alt" : "Deleted " + toRemove.size() + " alts", false, true);
    }

    private static String encodeField(String value) {
        return value == null ? "" : Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decodeField(String value) {
        return value == null || value.isEmpty() ? null
                : new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static String encodeAlt(Alt alt) {
        return CLIP_PREFIX + alt.type.name()
                + "|" + encodeField(alt.username)
                + "|" + encodeField(alt.uuid)
                + "|" + encodeField(alt.token)
                + "|" + encodeField(alt.refreshToken);
    }

    private static Alt decodeAlt(String line) {
        if (line == null || !line.startsWith(CLIP_PREFIX)) {
            return null;
        }

        String[] parts = line.substring(CLIP_PREFIX.length()).split("\\|", -1);

        if (parts.length < 5) {
            return null;
        }

        try {
            Alt.Type type = Alt.Type.valueOf(parts[0]);
            String username = decodeField(parts[1]);
            String uuid = decodeField(parts[2]);
            String token = decodeField(parts[3]);
            String refreshToken = decodeField(parts[4]);

            if (username == null || username.isEmpty()) {
                return null;
            }

            Alt alt = new Alt(username, uuid, token, type);
            alt.refreshToken = refreshToken;
            return alt;
        } catch (Exception e) {
            return null;
        }
    }

    private void copySelected() {
        if (selectedAlts.isEmpty()) {
            return;
        }

        StringBuilder copied = new StringBuilder();
        int count = 0;

        for (Alt alt : selectedAlts) {
            if (AltRepository.get().isSessionAlt(alt)) {
                continue;
            }

            if (copied.length() > 0) {
                copied.append('\n');
            }

            copied.append(encodeAlt(alt));
            count++;
        }

        if (count == 0) {
            setStatus("Nothing to copy", true);
            return;
        }

        setClipboardString(copied.toString());
        setStatus("Copied " + count + (count == 1 ? " alt" : " alts"), false);
    }

    private void pasteAlts() {
        String clipboard = getClipboardString();

        if (clipboard == null || clipboard.isEmpty()) {
            setStatus("Clipboard is empty", true);
            return;
        }

        List<Alt> pasted = new ArrayList<>();

        for (String line : clipboard.split("\\r?\\n")) {
            Alt alt = decodeAlt(line.trim());

            if (alt != null) {
                pasted.add(alt);
            }
        }

        if (pasted.isEmpty()) {
            setStatus("Clipboard has no alts", true);
            return;
        }

        for (Alt alt : pasted) {
            AltRepository.get().addAlt(alt);
        }

        refreshVisible();
        clearSelection();

        for (Alt alt : pasted) {
            selectedAlts.add(alt);
        }

        selectedAlts.retainAll(visible);
        selectedIndex = -1;

        for (int i = 0; i < visible.size(); i++) {
            if (selectedAlts.contains(visible.get(i))) {
                selectedIndex = i;
                break;
            }
        }

        startValidation();
        setStatus("Pasted " + pasted.size() + (pasted.size() == 1 ? " alt" : " alts"), false);
    }

    private static boolean hasUsableToken(String token) {
        return token != null && !token.isEmpty() && !token.equals("0") && !token.equals("-");
    }

    private void setStatus(String message, boolean error) {
        setStatus(message, error, false);
    }

    private void setStatus(String message, boolean error, boolean notify) {
        status = message;
        statusError = error;

        if (notify) {
            NotificationComponent.pop(NOTIFICATION, status);
        }
    }

    public void loginAddedAlt(Alt alt) {
        pendingSelection = alt;
        loggingIn = false;

        if (alt.type == Alt.Type.CRACKED) {
            SessionChanger.getInstance().setUserOffline(alt.username);
            mc.setSession(new Session(alt.username, alt.username, "0", "legacy"));
            VALIDATION.put(alt, Validation.VALID);
            alt.setValidationResult(true);
            AltRepository.get().save();
            setStatus("Logged in as " + alt.username, false, true);
        } else {
            applyLogin(alt, alt.username, alt.uuid, alt.token);
        }
    }

    private void applyLogin(Alt alt, String name, String uuid, String token) {
        if (!isUsableSession(name, uuid, token)) {
            setStatus("Login failed: incomplete session", true, true);
            return;
        }

        mc.setSession(new Session(name, uuid, token, "microsoft"));
        alt.username = name;
        alt.uuid = uuid;
        alt.token = token;
        VALIDATION.put(alt, Validation.VALID);
        alt.setValidationResult(true);
        AltRepository.get().save();
        setStatus("Logged in as " + name, false, true);
    }

    private void loginAlt(Alt alt) {
        if (loggingIn) {
            return;
        }

        loggingIn = true;
        setStatus("Logging in...", false);

        switch (alt.type) {
            case CRACKED:
                SessionChanger.getInstance().setUserOffline(alt.username);
                mc.setSession(new Session(alt.username, alt.username, "0", "legacy"));
                setStatus("Logged in as " + alt.username, false, true);
                loggingIn = false;
                break;
            case MICROSOFT:
            case BROWSER:
            case COOKIE:
                if (alt.refreshToken == null) {
                    setStatus("No stored refresh token", true, true);
                    loggingIn = false;
                    return;
                }
                startResolvedLogin(alt);
                break;
            case TOKEN:
            case SESSION:
                startResolvedLogin(alt);
                break;
            case LAUNCHER:
                Session launcher = AltRepository.get().getLauncherSession();

                if (launcher == null || !hasUsableToken(launcher.getToken())) {
                    setStatus("No launcher session on this machine", true, true);
                    loggingIn = false;
                    return;
                }

                applyLogin(alt, launcher.getUsername(), launcher.getPlayerID(), launcher.getToken());
                loggingIn = false;
                break;
        }
    }

    private static boolean isUsableSession(String name, String uuid, String token) {
        return name != null && !name.trim().isEmpty()
                && uuid != null && !uuid.trim().isEmpty()
                && hasUsableToken(token);
    }

    // always resolves a fresh token, name and uuid together:
    // a cached token whose profile name no longer matches is what makes online servers answer "invalid session"
    private void startResolvedLogin(Alt alt) {
        PENDING_LOGIN.add(alt);

        new Thread(() -> {
            ProfileService.Resolved resolved;

            try {
                resolved = ProfileService.resolve(alt);
            } catch (Exception e) {
                resolved = null;
            }

            final ProfileService.Resolved result = resolved;

            mc.addScheduledTask(() -> {
                PENDING_LOGIN.remove(alt);
                loggingIn = false;

                if (result == null || !result.isGood()
                        || !isUsableSession(result.username, result.uuid, result.mcToken)) {
                    setStatus(result != null && result.error != null ? result.error : "Login failed", true, true);
                    return;
                }

                if (result.refreshToken != null && !result.refreshToken.isEmpty()) {
                    alt.refreshToken = result.refreshToken;
                }

                applyLogin(alt, result.username, result.uuid, result.mcToken);
            });
        }, "Alt-Login").start();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();

        int wheel = Mouse.getEventDWheel();

        if (wheel != 0) {
            if (wheel > 0) {
                scrollOffset = Math.max(0, scrollOffset - 1);
            } else {
                scrollOffset = Math.min(maxScroll(), scrollOffset + 1);
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (searchField.isFocused()) {
            searchField.textboxKeyTyped(typedChar, keyCode);
            refreshVisible();
        } else if (handleListKey(keyCode)) {
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(new MainMenuScreen());
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    private boolean handleListKey(int keyCode) {
        if (isKeyComboCtrlA(keyCode)) {
            selectAll();
            return true;
        }

        if (isKeyComboCtrlC(keyCode)) {
            copySelected();
            return true;
        }

        if (isKeyComboCtrlV(keyCode)) {
            pasteAlts();
            return true;
        }

        if (keyCode == Keyboard.KEY_DELETE || keyCode == Keyboard.KEY_BACK) {
            deleteSelected();
            return true;
        }

        return false;
    }

    @Override
    public void updateScreen() {
        searchField.updateCursorCounter();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
