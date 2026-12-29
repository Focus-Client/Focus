package unlegit.focus.core.gui.alt.screens;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.core.gui.GuiClip;
import unlegit.focus.core.gui.alt.comp.Alt;
import unlegit.focus.core.gui.alt.comp.SessionDownload;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ViewAltScreen extends GuiScreen {

    // NOBODY WILL UNDERSTAND HOW LONG THIS TOOK TO MAKE THE SKIN PREVIEW WORK. I FUCKING HATE MINECRAFT'S RENDERING SYSTEM
    // THANKS TO CLAUDE FOR HELPING ME WITH THIS BECAUSE I WOULD HAVE NEVER FIGURED IT OUT ON MY OWN.

    private static final String NOTIFICATION = "Alt Manager";
    private static final int PANEL = 0xB4000000;
    private static final int PANEL_BORDER = 0x60000000;
    private static final int MUTED = 0xFFAAAAAA;
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;

    private static final int ID_REFRESH = 0;
    private static final int ID_EDIT = 1;
    private static final int ID_DONE = 2;
    private static final int ID_DOWNLOAD = 3;

    private static WorldClient previewWorld;
    private static PreviewRenderPlayer defaultRenderer;
    private static PreviewRenderPlayer slimRenderer;

    private final GuiScreen parent;
    private final List<Alt> alts;
    private final List<PreviewState> previews = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private String status = "";
    private boolean statusError;

    public ViewAltScreen(GuiScreen parent, Alt alt) {
        this(parent, Collections.singletonList(alt));
    }

    public ViewAltScreen(GuiScreen parent, List<Alt> alts) {
        this.parent = parent;
        this.alts = new ArrayList<>(alts);
    }

    private boolean isGrid() {
        return alts.size() > 1;
    }

    private Alt singleAlt() {
        return alts.get(0);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        setupPreviews();

        if (isGrid()) {
            layoutGrid();

            for (PreviewState state : previews) {
                int bw = Math.max(20, (state.w - 6) / 3);
                int bh = 18;
                int by = state.y + state.h + 4;

                buttonList.add(new AltButton(ID_REFRESH, state.x, by, bw, bh, "Refresh", state.alt, ID_REFRESH));
                buttonList.add(new AltButton(ID_EDIT, state.x + bw + 3, by, bw, bh, "Edit", state.alt, ID_EDIT));
                buttonList.add(new AltButton(ID_DOWNLOAD, state.x + (bw + 3) * 2, by, bw, bh, "Download", state.alt, ID_DOWNLOAD));
            }

            buttonList.add(new GuiButton(ID_DONE, width / 2 - 50, height - 48, 100, 20, "Done"));
        } else {
            int row1 = height - 48;
            int row2 = height - 24;
            int xL = width / 2 - 154;
            int xM = width / 2 - 50;
            int xR = width / 2 + 54;

            buttonList.add(new GuiButton(ID_REFRESH, xL, row1, 100, 20, "Refresh"));
            buttonList.add(new GuiButton(ID_EDIT, xM, row1, 100, 20, "Edit profile"));
            buttonList.add(new GuiButton(ID_DONE, xR, row1, 100, 20, "Done"));
            buttonList.add(new GuiButton(ID_DOWNLOAD, xM, row2, 100, 20, "Download session"));
        }

        super.initGui();
    }

    private UUID resolveUuid(Alt alt) {
        try {
            if (alt.uuid != null && !alt.uuid.isEmpty()) {
                String uuid = alt.uuid;

                if (!uuid.contains("-") && uuid.length() == 32) {
                    uuid = uuid.replaceFirst(
                            "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)",
                            "$1-$2-$3-$4-$5");
                }

                return UUID.fromString(uuid);
            }
        } catch (Exception ignored) {
        }

        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + (alt.username != null ? alt.username : "Player")).getBytes());
    }

    private static WorldClient getPreviewWorld() {
        if (previewWorld == null) {
            Minecraft client = Minecraft.getMinecraft();
            PlayerControllerMP controller = client.playerController;

            client.playerController = null;
            try {
                previewWorld = new WorldClient(
                        null,
                        new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
                        0,
                        EnumDifficulty.PEACEFUL,
                        client.mcProfiler);
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                client.playerController = controller;
            }
        }

        return previewWorld;
    }

    private void setupPreviews() {
        previews.clear();

        for (Alt alt : alts) {
            PreviewState state = new PreviewState(alt);
            previews.add(state);
            setupPreview(state);
        }
    }

    private void setupPreview(PreviewState state) {
        Alt alt = state.alt;
        state.player = null;
        state.error = false;

        UUID uuid = resolveUuid(alt);
        String name = alt.username != null ? alt.username : "Player";
        GameProfile profile = new GameProfile(uuid, name);
        World world = mc.theWorld;

        if (world == null) {
            world = getPreviewWorld();
        }

        if (world == null) {
            return;
        }

        try {
            PreviewPlayer player = new PreviewPlayer(world, profile);
            player.renderOffsetY = 0.0F;
            player.rotationYawHead = 0.0F;
            player.prevRotationYawHead = 0.0F;
            player.renderYawOffset = 0.0F;
            player.prevRenderYawOffset = 0.0F;
            player.rotationPitch = 0.0F;
            player.prevRotationPitch = 0.0F;
            player.getDataWatcher().updateObject(10, (byte) 0x7F);
            player.setSkin(DefaultPlayerSkin.getDefaultSkin(uuid),
                    DefaultPlayerSkin.getSkinType(uuid));
            state.player = player;
        } catch (Exception e) {
            e.printStackTrace();
            state.player = null;
            return;
        }

        loadSkin(state, uuid, name);
    }

    private void loadSkin(final PreviewState state, final UUID uuid, final String name) {
        new Thread(() -> {
            MinecraftProfileTexture skinTexture = null;

            try {
                Map<Type, MinecraftProfileTexture> textures =
                        mc.getSessionService().getTextures(new GameProfile(uuid, name), false);

                if (textures != null) {
                    skinTexture = textures.get(Type.SKIN);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            final MinecraftProfileTexture texture = skinTexture;

            mc.addScheduledTask(() -> {
                if (state.player == null) {
                    return;
                }

                if (texture != null) {
                    try {
                        mc.getSkinManager().loadSkin(texture, Type.SKIN, (type, location, profileTexture) -> {
                            if (type == Type.SKIN && state.player != null) {
                                String model = profileTexture != null ? profileTexture.getMetadata("model") : null;
                                state.player.setSkin(location, model);
                            }
                        });
                    } catch (Exception e) {
                        e.printStackTrace();
                        downloadFallbackSkin(state, uuid, name);
                    }
                } else {
                    downloadFallbackSkin(state, uuid, name);
                }
            });
        }, "Alt-Skin").start();
    }

    private void downloadFallbackSkin(final PreviewState state, final UUID uuid, final String name) {
        final String key = name != null && !name.isEmpty() ? name : (uuid != null ? uuid.toString() : "Player");

        new Thread(() -> {
            try {
                URLConnection connection = URI.create("https://mc-heads.net/skin/" + key).toURL().openConnection();
                connection.setRequestProperty("User-Agent", "Mozilla/5.0");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);

                BufferedImage image = ImageIO.read(connection.getInputStream());

                if (image == null) {
                    return;
                }

                if (image.getHeight() == 32) {
                    BufferedImage parsed = new ImageBufferDownload().parseUserSkin(image);

                    if (parsed != null) {
                        image = parsed;
                    }
                }

                final BufferedImage finalImage = image;
                final String model = isSlimSkin(finalImage) ? "slim" : "default";

                mc.addScheduledTask(() -> {
                    if (state.player == null) {
                        return;
                    }

                    DynamicTexture dynamicTexture = new DynamicTexture(finalImage);
                    ResourceLocation location = mc.getTextureManager()
                            .getDynamicTextureLocation("focus_alt_skin_" + key.replaceAll("[^A-Za-z0-9_.-]", "_"),
                                    dynamicTexture);

                    state.player.setSkin(location, model);
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, "Alt-Skin-Fallback").start();
    }

    private static PreviewRenderPlayer getPreviewRenderer(RenderManager manager, String skinType) {
        if ("slim".equals(skinType)) {
            if (slimRenderer == null) {
                slimRenderer = new PreviewRenderPlayer(manager, true);
            }
            return slimRenderer;
        }

        if (defaultRenderer == null) {
            defaultRenderer = new PreviewRenderPlayer(manager, false);
        }

        return defaultRenderer;
    }

    private static boolean isSlimSkin(BufferedImage image) {
        return image != null && image.getWidth() >= 64 && image.getHeight() >= 64
                && ((image.getRGB(54, 20) >> 24) & 0xFF) == 0;
    }

    private static void drawEntity(int posX, int posY, float scale, float mouseX, float mouseY,
                                   AbstractClientPlayer entity) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableDepth();
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) posX, (float) posY, 50.0F);
        GlStateManager.scale(-scale, scale, scale);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);

        float renderYawOffset = entity.renderYawOffset;
        float rotationYaw = entity.rotationYaw;
        float rotationPitch = entity.rotationPitch;
        float prevRotationYawHead = entity.prevRotationYawHead;
        float rotationYawHead = entity.rotationYawHead;

        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(-((float) Math.atan(mouseY / 40.0F)) * 20.0F, 1.0F, 0.0F, 0.0F);

        entity.renderYawOffset = (float) Math.atan(mouseX / 40.0F) * 20.0F;
        entity.rotationYaw = (float) Math.atan(mouseX / 40.0F) * 40.0F;
        entity.rotationPitch = -((float) Math.atan(mouseY / 40.0F)) * 20.0F;
        entity.rotationYawHead = entity.rotationYaw;
        entity.prevRotationYawHead = entity.rotationYaw;
        entity.prevRenderYawOffset = entity.renderYawOffset;

        RenderManager renderManager = Minecraft.getMinecraft().getRenderManager();
        renderManager.setPlayerViewY(180.0F);
        renderManager.setRenderShadow(false);

        int brightness = entity.getBrightnessForRender(1.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                brightness % 65536, brightness / 65536);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        try {
            getPreviewRenderer(renderManager, entity.getSkinType())
                    .doRender(entity, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        } finally {
            renderManager.setRenderShadow(true);
        }

        entity.renderYawOffset = renderYawOffset;
        entity.rotationYaw = rotationYaw;
        entity.rotationPitch = rotationPitch;
        entity.prevRotationYawHead = prevRotationYawHead;
        entity.rotationYawHead = rotationYawHead;

        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void layoutGrid() {
        int count = previews.size();
        int cols = Math.max(1, (int) Math.ceil(Math.sqrt(count)));
        int rows = Math.max(1, (int) Math.ceil(count / (double) cols));

        int left = 20;
        int right = width - 20;
        int top = 34;
        int bottom = height - 60;
        int cellW = Math.max(60, (right - left) / cols);
        int cellH = Math.max(90, (bottom - top) / rows);
        int reserved = 28 + 4 + 18 + 4;

        for (int i = 0; i < count; i++) {
            int col = i % cols;
            int row = i / cols;
            int cellX = left + col * cellW;
            int cellY = top + row * cellH;
            PreviewState state = previews.get(i);
            int w = Math.max(24, Math.min(cellW - 12, 220));
            int h = Math.max(30, Math.min(cellH - reserved, 260));
            int offsetY = cellY + Math.max(0, (cellH - (h + reserved)) / 2);

            state.x = cellX + (cellW - w) / 2;
            state.y = offsetY + 28;
            state.w = w;
            state.h = h;
            state.scale = Math.min(90f, Math.min(h * 0.42f, w * 0.45f));
        }
    }

    private void drawPreview(PreviewState state, int mouseX, int mouseY) {
        int cx = state.x + state.w / 2;

        if (isGrid()) {
            String name = state.alt.getDisplayName();

            if (fontRendererObj.getStringWidth(name) > state.w) {
                name = fontRendererObj.trimStringToWidth(name, state.w - 6) + "...";
            }

            drawCenteredString(fontRendererObj, name, cx, state.y - 22, 0xFFFFFF);

            String meta = state.alt.getTypeLabel() + "  |  " + state.alt.getRelativeTime() + " by " + state.alt.addedBy;

            if (fontRendererObj.getStringWidth(meta) > state.w) {
                meta = fontRendererObj.trimStringToWidth(meta, state.w - 6) + "...";
            }

            drawCenteredString(fontRendererObj, meta, cx, state.y - 11, MUTED);
        }

        drawRect(state.x - 1, state.y - 1, state.x + state.w + 1, state.y + state.h + 1, PANEL_BORDER);
        drawRect(state.x, state.y, state.x + state.w, state.y + state.h, PANEL);

        if (state.player != null) {
            int entityX = state.x + state.w / 2;
            int entityY = state.y + state.h / 2 + Math.round(state.scale * 0.9f);
            float lookX = (float) entityX - mouseX;
            float lookY = (float) entityY - state.scale * 1.62f - mouseY;

            GuiClip.begin(state.x, state.y, state.x + state.w, state.y + state.h);

            try {
                drawEntity(entityX, entityY, state.scale, lookX, lookY, state.player);
            } catch (Exception e) {
                e.printStackTrace();
                state.error = true;
            } finally {
                GuiClip.end();
            }

            if (state.error) {
                drawCenteredString(fontRendererObj, "Preview unavailable", cx,
                        state.y + state.h / 2 - 4, RED);
            }
        } else {
            drawCenteredString(fontRendererObj, "No preview", cx, state.y + state.h / 2 - 4, MUTED);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        if (isGrid()) {
            drawCenteredString(fontRendererObj, "Viewing " + alts.size() + " alts", width / 2, 8, 0xFFFFFF);
        } else {
            Alt alt = singleAlt();
            drawCenteredString(fontRendererObj, "Viewing " + alt.getDisplayName(), width / 2, 8, 0xFFFFFF);

            String meta = alt.getTypeLabel() + "  |  " + alt.getRelativeTime() + " by " + alt.addedBy;
            drawCenteredString(fontRendererObj, meta, width / 2, 20, MUTED);

            panelW = 220;
            panelH = 260;
            panelX = (width - panelW) / 2;
            panelY = (height - 36 - panelH) / 2;

            drawCenteredString(fontRendererObj, "Skin preview", width / 2, panelY - 12, MUTED);

            PreviewState state = previews.get(0);
            state.x = panelX;
            state.y = panelY;
            state.w = panelW;
            state.h = panelH;
            state.scale = Math.min(90f, panelH * 0.42f);
        }

        for (PreviewState state : previews) {
            drawPreview(state, mouseX, mouseY);
        }

        if (!status.isEmpty()) {
            drawCenteredString(fontRendererObj, fontRendererObj.trimStringToWidth(status, width - 40),
                    width / 2, height - 60, statusError ? RED : GREEN);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void refreshAlt(Alt alt) {
        status = "";

        for (PreviewState state : previews) {
            if (state.alt == alt) {
                setupPreview(state);
                return;
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button instanceof AltButton) {
            AltButton altButton = (AltButton) button;

            switch (altButton.action) {
                case ID_REFRESH:
                    refreshAlt(altButton.alt);
                    break;
                case ID_EDIT:
                    mc.displayGuiScreen(new EditAltScreen(this, altButton.alt));
                    break;
                case ID_DOWNLOAD:
                    SessionDownload.Result result = SessionDownload.download(altButton.alt);

                    if (result.ok) {
                        notifyStatus("Saved " + result.file.getName() + " to Downloads", false);
                    } else {
                        notifyStatus(result.error, true);
                    }
                    break;
            }
            return;
        }

        switch (button.id) {
            case ID_REFRESH:
                status = "";
                setupPreviews();
                break;
            case ID_EDIT:
                mc.displayGuiScreen(new EditAltScreen(this, singleAlt()));
                break;
            case ID_DONE:
                mc.displayGuiScreen(parent);
                break;
            case ID_DOWNLOAD:
                SessionDownload.Result result = SessionDownload.download(singleAlt());

                if (result.ok) {
                    notifyStatus("Saved " + result.file.getName() + " to Downloads", false);
                } else {
                    notifyStatus(result.error, true);
                }
                break;
        }
    }

    private void notifyStatus(String message, boolean error) {
        status = message;
        statusError = error;
        NotificationComponent.pop(NOTIFICATION, message);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            mc.displayGuiScreen(parent);
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private static class AltButton extends GuiButton {

        final Alt alt;
        final int action;

        AltButton(int id, int x, int y, int w, int h, String text, Alt alt, int action) {
            super(id, x, y, w, h, text);
            this.alt = alt;
            this.action = action;
        }
    }

    private static class PreviewState {

        final Alt alt;
        PreviewPlayer player;
        boolean error;
        int x;
        int y;
        int w;
        int h;
        float scale = 50f;

        PreviewState(Alt alt) {
            this.alt = alt;
        }
    }

    private static class PreviewPlayer extends EntityOtherPlayerMP {

        private ResourceLocation skinLocation;
        private String skinModel = "default";

        PreviewPlayer(World world, GameProfile profile) {
            super(world, profile);
        }

        void setSkin(ResourceLocation location, String model) {
            this.skinLocation = location;

            if (model != null && !model.isEmpty()) {
                this.skinModel = model;
            }
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        protected NetworkPlayerInfo getPlayerInfo() {
            return null;
        }

        @Override
        public ResourceLocation getLocationSkin() {
            return skinLocation != null ? skinLocation : DefaultPlayerSkin.getDefaultSkin(getUniqueID());
        }

        @Override
        public String getSkinType() {
            return skinModel;
        }

        @Override
        public ResourceLocation getLocationCape() {
            return null;
        }

        @Override
        public boolean hasSkin() {
            return true;
        }

        @Override
        public int getBrightnessForRender(float partialTicks) {
            return 15728880;
        }
    }

    private static class PreviewRenderPlayer extends RenderPlayer {

        PreviewRenderPlayer(RenderManager manager, boolean slim) {
            super(manager, slim);
        }

        @Override
        protected boolean canRenderName(AbstractClientPlayer entity) {
            return false;
        }
    }
}
