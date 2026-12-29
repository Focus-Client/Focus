// pika network antikill or smhtn
// vibed
// but i found the idea myeslf on tech laptop on moon client
// may need more crap postponed
// like more packets
class DeathDodge : Module {
    int ignoreTarget = settings::addMode("Ignore Target", "velocity,teleport", "velocity");
    int delayMs = settings::addNumber("Delay (ms)", 1000.0, 0.0, 5000.0, 50.0);
    int healthThreshold = settings::addNumber("Health Threshold", 6.0, 0.0, 20.0, 0.5);
    int armWindowMs = settings::addNumber("Arm Window (ms)", 1500.0, 100.0, 10000.0, 100.0);

    bool armed = false;
    int64 armedAt = 0;

    DeathDodge() { super("DeathDodge", "delays a velocity or teleport packet when you're low", "Combat"); }

    void onEnable() { armed = false; }
    void onDisable() { armed = false; }

    void onDamage() {
        if (!player::inWorld()) return;

        if (player::health() <= settings::getNumber(healthThreshold)) {
            armed = true;
            armedAt = client::time();
        }
    }

    void onServerPacket() {
        if (!armed) return;

        if (client::time() - armedAt > int64(settings::getNumber(armWindowMs))) {
            armed = false;
            return;
        }

        string target = settings::getMode(ignoreTarget);
        string packet = event::packet();
        bool isTarget = (target == "velocity" && packet == "S12PacketEntityVelocity")
                || (target == "teleport" && packet == "S08PacketPlayerPosLook");

        if (!isTarget) return;

        event::delay(int(settings::getNumber(delayMs)));
        armed = false;
    }
}
