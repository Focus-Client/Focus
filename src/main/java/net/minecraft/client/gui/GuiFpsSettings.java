package net.minecraft.client.gui;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;

public class GuiFpsSettings extends GuiScreen
{
    private GuiScreen prevScreen;
    protected String title;
    private GameSettings settings;

    private static final String[] toggles = new String[] {"Reduce Particles", "Disable Config Auto Save", "Adaptive Render Distance", "Cull Distant Entities", "Occlusion Culling", "Optimize Memory", "Batch Rendering"};

    private final GuiPageButtonList.GuiResponder responder = new GuiPageButtonList.GuiResponder()
    {
        public void func_175321_a(int id, boolean value)
        {
        }

        public void onTick(int id, float value)
        {
            if (id == 110)
            {
                GuiFpsSettings.this.settings.fpsGcInterval = quantize(value, 10.0F, 120.0F, 5.0F);
            }

            if (id == 111)
            {
                GuiFpsSettings.this.settings.fpsEntityCullDistance = quantize(value, 32.0F, 256.0F, 16.0F);
            }
        }

        public void func_175319_a(int id, String value)
        {
        }
    };

    public GuiFpsSettings(GuiScreen prevScreen, GameSettings settings)
    {
        this.prevScreen = prevScreen;
        this.settings = settings;
    }

    public void initGui()
    {
        this.title = "FPS Enhancer";
        this.buttonList.clear();
        int startY = this.height / 6 - 12;

        for (int i = 0; i < toggles.length; ++i)
        {
            int j = this.width / 2 - 155 + i % 2 * 160;
            int k = startY + 21 * (i / 2);
            GuiButton toggle = new GuiButton(100 + i, j, k, 150, 20, getToggleLabel(i));

            if (i == toggles.length - 1 && toggles.length % 2 == 1)
            {
                toggle.setWidth(310);
            }

            this.buttonList.add(toggle);
        }

        int l = startY + 21 * ((toggles.length + 1) / 2);
        this.buttonList.add(new GuiSlider(this.responder, 110, this.width / 2 - 155, l, "GC Interval", 10.0F, 120.0F, this.settings.fpsGcInterval, (id, name, value) -> name + ": " + quantize(value, 10.0F, 120.0F, 5.0F) + "s"));
        this.buttonList.add(new GuiSlider(this.responder, 111, this.width / 2 - 155 + 160, l, "Entity Cull Distance", 32.0F, 256.0F, this.settings.fpsEntityCullDistance, (id, name, value) -> name + ": " + quantize(value, 32.0F, 256.0F, 16.0F) + "m"));
        this.buttonList.add(new GuiButton(200, this.width / 2 - 75, l + 21, 150, 20, I18n.format("gui.done", new Object[0])));
    }

    private static int quantize(float value, float min, float max, float step)
    {
        int i = Math.round(value / step) * (int) step;
        return Math.max((int) min, Math.min((int) max, i));
    }

    private String getToggleLabel(int index)
    {
        boolean enabled = isToggleEnabled(index);
        return toggles[index] + ": " + (enabled ? "ON" : "OFF");
    }

    private boolean isToggleEnabled(int index)
    {
        switch (index)
        {
            case 0: return this.settings.fpsReduceParticles;
            case 1: return this.settings.fpsDisableConfigAutoSave;
            case 2: return this.settings.fpsAdaptiveRenderDistance;
            case 3: return this.settings.fpsCullDistantEntities;
            case 4: return this.settings.fpsCullInvisibleEntities;
            case 5: return this.settings.fpsOptimizeMemory;
            case 6: return this.settings.fpsBatchRendering;
            default: return false;
        }
    }

    private void setToggleEnabled(int index, boolean enabled)
    {
        switch (index)
        {
            case 0: this.settings.fpsReduceParticles = enabled; break;
            case 1: this.settings.fpsDisableConfigAutoSave = enabled; break;
            case 2: this.settings.fpsAdaptiveRenderDistance = enabled; break;
            case 3: this.settings.fpsCullDistantEntities = enabled; break;
            case 4: this.settings.fpsCullInvisibleEntities = enabled; break;
            case 5: this.settings.fpsOptimizeMemory = enabled; break;
            case 6: this.settings.fpsBatchRendering = enabled; break;
        }
    }

    protected void actionPerformed(GuiButton button)
    {
        if (button.enabled)
        {
            if (button.id >= 100 && button.id < 100 + toggles.length)
            {
                int index = button.id - 100;
                setToggleEnabled(index, !isToggleEnabled(index));
                button.displayString = getToggleLabel(index);
            }

            if (button.id == 200)
            {
                this.mc.gameSettings.saveOptions();
                this.mc.displayGuiScreen(this.prevScreen);
            }
        }
    }

    public void onGuiClosed()
    {
        this.mc.gameSettings.saveOptions();
    }

    public void drawScreen(int mouseX, int mouseY, float partialTicks)
    {
        this.drawDefaultBackground();
        this.drawCenteredString(this.fontRendererObj, this.title, this.width / 2, 15, 16777215);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
