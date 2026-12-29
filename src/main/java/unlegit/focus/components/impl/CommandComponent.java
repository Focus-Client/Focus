package unlegit.focus.components.impl;

import lombok.Getter;
import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.core.commands.impl.*;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.input.SendChatEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class CommandComponent {
    public static final CommandComponent INSTANCE = new CommandComponent();

    private static final String PREFIX = ".";
    private static final String IRC_PREFIX = ",";

    @Getter
    private final Map<String, Command> commands = new HashMap<>();

    private CommandComponent() {
        addCommand(new HelpCommand());
        addCommand(new ToggleCommand());
        addCommand(new ConfigCommand());
        addCommand(new BindCommand());
        addCommand(new BindsCommand());
        addCommand(new FriendCommand());
        addCommand(new NameCommand());
        addCommand(new HideCommand());
        addCommand(new ModuleCommand());
        addCommand(new FakePlayerCommand());
        addCommand(new VClipCommand());
        addCommand(new ClientNameCommand());
        addCommand(new VisualsCommand());
        addCommand(new ScriptsCommand());
        addCommand(new DenickCommand());
    }

    public void addCommand(Command command) {
        commands.put(command.getName(), command);
    }

    public boolean processor(String input) {
        if (input == null || input.isEmpty() || !input.startsWith(PREFIX)) {
            return false;
        }

        String content = input.substring(PREFIX.length()).trim();
        String[] parts = content.split("\\s+");
        Command command = findCommand(parts[0]);

        if (command == null) {
            Focus.Logger.chatLog("Command does not exist.");
            return true;
        }

        command.execute(Arrays.copyOfRange(parts, 1, parts.length));
        return true;
    }

    public boolean handleMessages(String text) {
        return text != null && text.startsWith(PREFIX) && processor(text);
    }

    private Command findCommand(String name) {
        for (Command command : commands.values()) {
            if (command.matches(name)) {
                return command;
            }
        }
        return null;
    }

    @EventLink
    public void onChatMessage(SendChatEvent event) {
        String message = event.message;
        if (message == null) {
            return;
        }

        if (message.startsWith(IRC_PREFIX)) {
            String text = message.substring(IRC_PREFIX.length()).trim();

            event.setCancelled(true);
            return;
        }

        if (handleMessages(message)) {
            event.setCancelled(true);
        }
    }
}
