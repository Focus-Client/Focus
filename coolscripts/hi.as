class Hi : Module {
    Hi() { super("Hi", "says hi", "Visual"); }
    void onEnable() { chat::print("on"); }
    void onTick() { chat::print("tick"); }
}
