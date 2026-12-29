package unlegit.focus.core.gui.alt.screens;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.core.gui.alt.comp.Alt;
import unlegit.focus.core.gui.alt.comp.AltRepository;
import unlegit.focus.core.gui.alt.comp.ProfileService;
import unlegit.focus.core.gui.alt.comp.SessionDownload;
import unlegit.focus.core.rendering.lwjgl.Keyboard;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;

public class EditAltScreen extends GuiScreen {

    private static final String NOTIFICATION = "Alt Manager";
    private static final int MUTED = 0xFFAAAAAA;
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;
    private static final int FIELD_W = 140;

    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String NUMBERS = "0123456789";
    private static final SecureRandom RNG = new SecureRandom();

    private static final int ID_RANDOM = 0;
    private static final int ID_SET_NAME = 1;
    private static final int ID_SET_SKIN = 2;
    private static final int ID_REFRESH = 3;
    private static final int ID_DONE_EDIT = 4;
    private static final int ID_DONE = 5;
    private static final int ID_DOWNLOAD = 6;

    private final GuiScreen parent;
    private final Alt alt;

    private GuiTextField nameField;
    private int fieldY;
    private String status = "";
    private boolean statusError;
    private boolean busy;

    public EditAltScreen(GuiScreen parent, Alt alt) {
        this.parent = parent;
        this.alt = alt;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();

        int fieldX = width / 2 - 95;
        fieldY = 64;

        nameField = new GuiTextField(20, fontRendererObj, fieldX, fieldY, FIELD_W, 20);
        nameField.setMaxStringLength(16);
        nameField.setText(alt.username != null ? alt.username : "");
        nameField.setFocused(true);

        buttonList.add(new GuiButton(ID_RANDOM, fieldX + FIELD_W + 5, fieldY, 45, 20, "Random"));

        int row1 = height - 48;
        int row2 = height - 24;
        int xL = width / 2 - 154;
        int xM = width / 2 - 50;
        int xR = width / 2 + 54;

        buttonList.add(new GuiButton(ID_SET_NAME, xL, row1, 100, 20, "Set name"));
        buttonList.add(new GuiButton(ID_SET_SKIN, xM, row1, 100, 20, "Set skin"));
        buttonList.add(new GuiButton(ID_REFRESH, xR, row1, 100, 20, "Refresh"));
        buttonList.add(new GuiButton(ID_DOWNLOAD, xL, row2, 100, 20, "Download Session"));
        buttonList.add(new GuiButton(ID_DONE_EDIT, xM, row2, 100, 20, "Done editing"));
        buttonList.add(new GuiButton(ID_DONE, xR, row2, 100, 20, "Done"));

        super.initGui();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        drawCenteredString(fontRendererObj, "Editing account", width / 2, 8, 0xFFFFFF);
        drawCenteredString(fontRendererObj, alt.getDisplayName() + "  |  " + alt.getTypeLabel(),
                width / 2, 20, MUTED);
        drawCenteredString(fontRendererObj, "Username", width / 2, fieldY - 12, MUTED);

        nameField.drawTextBox();

        if (!status.isEmpty()) {
            drawCenteredString(fontRendererObj, fontRendererObj.trimStringToWidth(status, width - 40),
                    width / 2, height - 60, statusError ? RED : GREEN);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case ID_RANDOM:
                StringBuilder sb = new StringBuilder();

                for (int i = 0; i < 4; i++) {
                    sb.append(LETTERS.charAt(RNG.nextInt(LETTERS.length())));
                }
                for (int i = 0; i < 4; i++) {
                    sb.append(NUMBERS.charAt(RNG.nextInt(NUMBERS.length())));
                }

                nameField.setText(sb.toString());
                break;
            case ID_SET_NAME:
                doSetName();
                break;
            case ID_SET_SKIN:
                pickSkinFile();
                break;
            case ID_REFRESH:
                doRefresh();
                break;
            case ID_DONE_EDIT:
            case ID_DONE:
                mc.displayGuiScreen(parent);
                break;
            case ID_DOWNLOAD:
                doDownload();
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

    private void doSetName() {
        if (busy) {
            return;
        }

        String name = nameField.getText().trim();

        if (name.isEmpty()) {
            notifyStatus("Enter a username", true);
            return;
        }

        busy = true;
        setStatus("Setting name...", false);

        new Thread(() -> {
            ProfileService.Result result = ProfileService.setName(alt, name);

            mc.addScheduledTask(() -> {
                busy = false;

                if (result.ok) {
                    updateAlt(result);
                    notifyStatus("Name changed to " + alt.username, false);
                } else {
                    notifyStatus(result.error, true);
                }
            });
        }, "Set-Name").start();
    }

    private void pickSkinFile() {
        if (busy) {
            return;
        }

        Frame owner = null;
        FileDialog dialog = null;

        try {
            owner = new Frame();
            dialog = new FileDialog(owner, "Select skin PNG", FileDialog.LOAD);

            File downloads = new File(System.getProperty("user.home", "."), "Downloads");

            if (downloads.isDirectory()) {
                dialog.setDirectory(downloads.getAbsolutePath());
            }

            dialog.setFile("*.png");
            dialog.setFilenameFilter((dir, name) -> name.toLowerCase().endsWith(".png"));
            dialog.setVisible(true);

            String directory = dialog.getDirectory();
            String file = dialog.getFile();

            if (directory != null && file != null) {
                doSetSkin(new File(directory, file));
            }
        } catch (Exception e) {
            notifyStatus("Could not open file picker", true);
        } finally {
            if (dialog != null) {
                dialog.dispose();
            }
            if (owner != null) {
                owner.dispose();
            }
        }
    }

    private void doSetSkin(File file) {
        busy = true;
        setStatus("Uploading skin...", false);

        new Thread(() -> {
            ProfileService.Result result = ProfileService.setSkin(alt, file);

            mc.addScheduledTask(() -> {
                busy = false;

                if (result.ok) {
                    updateAlt(result);
                    notifyStatus("Skin changed", false);
                } else {
                    notifyStatus(result.error, true);
                }
            });
        }, "Set-Skin").start();
    }

    private void doRefresh() {
        if (busy) {
            return;
        }

        busy = true;
        setStatus("Refreshing profile...", false);

        new Thread(() -> {
            ProfileService.Result result = ProfileService.refresh(alt);

            mc.addScheduledTask(() -> {
                busy = false;

                if (result.ok) {
                    updateAlt(result);
                    notifyStatus("Profile refreshed", false);
                } else {
                    notifyStatus(result.error, true);
                }
            });
        }, "Refresh-Profile").start();
    }

    private void doDownload() {
        SessionDownload.Result result = SessionDownload.download(alt);

        if (result.ok) {
            notifyStatus("Saved " + result.file.getName() + " to Downloads", false);
        } else {
            notifyStatus(result.error, true);
        }
    }

    private void updateAlt(ProfileService.Result result) {
        if (result.username != null && !result.username.isEmpty()) {
            alt.username = result.username;
        }
        if (result.uuid != null && !result.uuid.isEmpty()) {
            alt.uuid = result.uuid;
        }
        if (result.refreshToken != null && !result.refreshToken.isEmpty()) {
            alt.refreshToken = result.refreshToken;
        }
        if (result.mcToken != null && !result.mcToken.isEmpty()
                && (alt.type == Alt.Type.TOKEN || alt.type == Alt.Type.SESSION)) {
            alt.token = result.mcToken;
        }

        AltRepository.get().save();
        nameField.setText(alt.username != null ? alt.username : "");
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        nameField.mouseClicked(mouseX, mouseY, mouseButton);
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }

        if (keyCode == Keyboard.KEY_RETURN) {
            doSetName();
            return;
        }

        nameField.textboxKeyTyped(typedChar, keyCode);
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void updateScreen() {
        nameField.updateCursorCounter();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
