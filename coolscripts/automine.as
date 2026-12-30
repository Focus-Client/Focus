const bool packetMine = false;
class AutoMine : Module {
    bool auraWasOn = false;

    AutoMine() { super("AutoMine", "mines for you", "Player"); }

    void onEnable() {
        auraWasOn = false;
        packets::resetMine();
    }

    void onTick() {
        if (!player::inWorld()) return;

        // turn off killaura
        if (modules::enabled("Kill Aura")) {
            modules::setEnabled("Kill Aura", false);
            auraWasOn = true;
        }

        if (packetMine) {
            packets::mine();
        } else {
            player::holdAttack(true);
        }
    }

    void onDisable() {
        if (!player::inWorld()) return;
        if (!packetMine) player::holdAttack(false);
        if (auraWasOn) modules::setEnabled("Kill Aura", true);
    }
}
