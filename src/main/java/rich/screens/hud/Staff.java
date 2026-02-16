package rich.screens.hud;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import rich.client.draggables.HudOpacity;
import rich.client.draggables.AbstractHudElement;
import rich.util.ColorUtil;
import rich.util.animations.Animation;
import rich.util.animations.Decelerate;
import rich.util.animations.Direction;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

public class Staff extends AbstractHudElement {

    private static final Pattern NAME_PATTERN = Pattern.compile("^\\w{3,16}$");
    private static final Identifier STEVE_SKIN = Identifier.of("minecraft", "textures/entity/player/wide/steve.png");

    // Prefix mapping from old base
    private static final Map<String, String> CHAR_TO_NAME = new HashMap<>();
    private static final Map<String, Integer> PREFIX_COLORS = new HashMap<>();

    static {
        // Player ranks
        CHAR_TO_NAME.put("\ua500", "player");
        CHAR_TO_NAME.put("\ua504", "hero");
        CHAR_TO_NAME.put("\ua508", "titan");
        CHAR_TO_NAME.put("\ua512", "avenger");
        CHAR_TO_NAME.put("\ua516", "overlord");
        CHAR_TO_NAME.put("\ua520", "magister");
        CHAR_TO_NAME.put("\ua524", "imperator");
        CHAR_TO_NAME.put("\ua528", "dragon");
        CHAR_TO_NAME.put("\ua532", "bull");
        CHAR_TO_NAME.put("\ua552", "rabbit");
        CHAR_TO_NAME.put("\ua536", "tiger");
        CHAR_TO_NAME.put("\ua544", "dracula");
        CHAR_TO_NAME.put("\ua556", "bunny");
        CHAR_TO_NAME.put("\ua540", "hydra");
        CHAR_TO_NAME.put("\ua548", "cobra");

        // Staff ranks
        CHAR_TO_NAME.put("\ua501", "media");
        CHAR_TO_NAME.put("\ua505", "yt");
        CHAR_TO_NAME.put("\ua560", "d.helper");
        CHAR_TO_NAME.put("\ua509", "helper");
        CHAR_TO_NAME.put("\ua513", "ml.moder");
        CHAR_TO_NAME.put("\ua517", "moder");
        CHAR_TO_NAME.put("\ua521", "moder+");
        CHAR_TO_NAME.put("\ua525", "st.moder");
        CHAR_TO_NAME.put("\ua529", "gl.moder");
        CHAR_TO_NAME.put("\ua533", "ml.admin");
        CHAR_TO_NAME.put("\ua537", "admin");

        // Colors
        PREFIX_COLORS.put("media", new Color(255, 0, 0, 255).getRGB());
        PREFIX_COLORS.put("yt", new Color(255, 0, 0, 255).getRGB());
        PREFIX_COLORS.put("d.helper", new Color(255, 255, 0, 255).getRGB());
        PREFIX_COLORS.put("helper", new Color(255, 255, 0, 255).getRGB());
        PREFIX_COLORS.put("ml.moder", new Color(0, 255, 255, 255).getRGB());
        PREFIX_COLORS.put("moder", new Color(0, 0, 255, 255).getRGB());
        PREFIX_COLORS.put("moder+", new Color(0, 0, 255, 255).getRGB());
        PREFIX_COLORS.put("st.moder", new Color(128, 0, 128, 255).getRGB());
        PREFIX_COLORS.put("gl.moder", new Color(128, 0, 128, 255).getRGB());
        PREFIX_COLORS.put("ml.admin", new Color(0, 255, 255, 255).getRGB());
        PREFIX_COLORS.put("admin", new Color(255, 0, 0, 255).getRGB());
        PREFIX_COLORS.put("Vanish", new Color(255, 0, 0, 255).getRGB());
    }

    private final Map<PlayerListEntry, Animation> staffMap = new HashMap<>();
    private final Set<String> notifiedPlayers = new HashSet<>();

    private long lastColorChange = 0;
    private int currentColorIndex = 0;

    // Glass settings
    private int glassOpacity = 180;
    private int glassStrength = 30;
    private float blurQuality = 12f;
    private int accentColor = 0xFF6A6AFF;

    public Staff() {
        super("Staff", 115, 40, 100, 50, true);
    }

    @Override
    public boolean visible() {
        return !staffMap.isEmpty() || isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        if (mc.world == null || mc.player == null || mc.getNetworkHandler() == null) {
            staffMap.clear();
            return;
        }

        Collection<PlayerListEntry> playerList = mc.getNetworkHandler().getPlayerList();
        Scoreboard scoreboard = mc.world.getScoreboard();
        Set<String> addedNames = new HashSet<>();

        // Handle chat preview
        if (staffMap.isEmpty() && isChat(mc.currentScreen)) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastColorChange >= 1000) {
                currentColorIndex = (currentColorIndex + 1) % PREFIX_COLORS.size();
                lastColorChange = System.currentTimeMillis();
            }
            return;
        }

        // Detect vanished staff from teams
        List<Team> teams = new ArrayList<>(scoreboard.getTeams());
        teams.sort(Comparator.comparing(Team::getName));

        for (Team team : teams) {
            Collection<String> members = team.getPlayerList();
            if (members.size() != 1) continue;

            String name = members.iterator().next();
            if (!NAME_PATTERN.matcher(name).matches()) continue;
            if (addedNames.contains(name)) continue;

            boolean isOnline = playerList.stream()
                    .anyMatch(e -> e.getProfile() != null && name.equals(e.getProfile().name()));
            if (isOnline) continue;

            // Check if already in staff map
            if (staffMap.keySet().stream().anyMatch(e -> e.getProfile().name().equals(name))) continue;

            // Extract prefix from team
            String teamPrefix = team.getPrefix().getString();
            String prefix = CHAR_TO_NAME.entrySet().stream()
                    .filter(e -> teamPrefix.contains(e.getKey()))
                    .map(Map.Entry::getValue)
                    .findFirst()
                    .orElse("");

            // Create display name
            MutableText displayName = Text.empty();
            displayName.append(Text.literal("[").formatted(Formatting.GRAY))
                    .append(Text.literal(prefix.isEmpty() ? "V" : prefix).formatted(Formatting.RESET))
                    .append(Text.literal("] ").formatted(Formatting.GRAY))
                    .append(Text.literal(name).formatted(Formatting.GRAY));

            // Create fake entry for vanished player
            GameProfile fakeProfile = new GameProfile(UUID.randomUUID(), name);
            PlayerListEntry fakeEntry = new PlayerListEntry(fakeProfile, mc.isInSingleplayer());
            fakeEntry.setDisplayName(displayName);

            staffMap.put(fakeEntry, new Decelerate().setMs(150).setValue(1));
            addedNames.add(name);
        }

        // Remove players who are no longer vanished
        staffMap.entrySet().removeIf(entry -> {
            String name = entry.getKey().getProfile().name();
            boolean inPlayerList = playerList.stream()
                    .anyMatch(p -> p.getProfile().name().equals(name));
            boolean inTeam = scoreboard.getTeams().stream()
                    .flatMap(t -> t.getPlayerList().stream())
                    .anyMatch(name::equals);

            boolean shouldRemove = inPlayerList || !inTeam;

            if (shouldRemove) {
                entry.getValue().setDirection(Direction.BACKWARDS);
            }

            return entry.getValue().isFinished(Direction.BACKWARDS);
        });
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        // Apply global opacity
        alpha = HudOpacity.applyGlobalOpacity(alpha);
        // Apply global blur
        float blurQuality = HudOpacity.getGlobalBlur();

        // Glass colors
        int glassColor = ColorUtil.applyAlpha(new Color(16, 17, 18, 255).getRGB(), glassOpacity * alpha / 255);
        int outlineColor = ColorUtil.applyAlpha(new Color(255, 255, 255, 80).getRGB(), (int)(glassStrength * 2.55f * alpha / 255));
        int accent = ColorUtil.applyAlpha(accentColor, alpha);

        long activeStaff = staffMap.entrySet().stream()
                .filter(e -> !e.getValue().isFinished(Direction.BACKWARDS))
                .count();
        String staffCountText = String.valueOf(activeStaff);
        float textWidth = Fonts.BOLD.getWidth(staffCountText, 6f);
        float boxWidth = textWidth + 6;

        float headerHeight = 18f;
        float listY = getY() + headerHeight;
        float width = Math.max(100, getWidth());

        // Header
        Render2D.blur(getX(), getY(), width, headerHeight, blurQuality, 4, glassColor);
        Render2D.rect(getX(), getY(), width, headerHeight, glassColor, 4, 0, 4, 0);
        Render2D.outline(getX(), getY(), width, headerHeight, 0.5f, outlineColor, 4, 0, 4, 0);

        // Active count
        Fonts.BOLD.draw("Active:", getX() + width - boxWidth - 22, getY() + 7, 5f, ColorUtil.applyAlpha(0xFFAAAAAA, (int)(alpha * 0.7f)));
        Fonts.BOLD.draw(staffCountText, getX() + width - boxWidth - 3, getY() + 7, 6f, accent);

        // Divider
        Render2D.rect(getX() + 18, getY() + 5, 0.5f, 6, ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f)), 0);

        // Calculate list height
        float rowHeight = 12f;
        float listHeight = (staffMap.isEmpty() && isChat(mc.currentScreen) ? 1 : staffMap.size()) * rowHeight + 4;

        // List background
        Render2D.blur(getX(), listY, width, listHeight, blurQuality, 4, glassColor);
        Render2D.rect(getX(), listY, width, listHeight, glassColor, 0, 4, 0, 4);
        Render2D.outline(getX(), listY, width, listHeight, 0.5f, outlineColor, 0, 4, 0, 4);

        // Icon and title
        Fonts.ICONS.draw("E", getX() + 5f, getY() + 6.5f, 7f, accent);
        Fonts.BOLD.draw("Staff", getX() + 22, getY() + 6.5f, 6.5f, ColorUtil.applyAlpha(-1, alpha));

        // Draw staff list
        float currentY = listY + 4;
        int maxWidth = 80;

        Collection<PlayerListEntry> playerList = mc.getNetworkHandler() != null ?
                mc.getNetworkHandler().getPlayerList() : Collections.emptyList();

        if (staffMap.isEmpty() && isChat(mc.currentScreen)) {
            // Example entry
            String exampleName = "ExampleStaff";
            String prefix = "Vanish";
            int textColor = ColorUtil.applyAlpha(-1, alpha);
            int prefixColor = PREFIX_COLORS.getOrDefault(prefix, new Color(225, 225, 255, 255).getRGB());
            int prefixColorAlpha = ColorUtil.applyAlpha(prefixColor, alpha);

            // Example face (use player skin or steve)
            Identifier skin = STEVE_SKIN;
            if (mc.player != null && mc.getNetworkHandler() != null) {
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                if (entry != null) {
                    skin = entry.getSkinTextures().body().texturePath();
                }
            }
            Render2D.texture(skin, getX() + 4, currentY - 1, 9, 9,
                    8f/64f, 8f/64f, 16f/64f, 16f/64f, textColor, 0, 2);

            Render2D.rect(getX() + 16, currentY, 0.5f, 7,
                    ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f)), 0);

            Fonts.BOLD.draw(exampleName, getX() + 20, currentY + 1, 6f, textColor);

            float prefixWidth = Fonts.BOLD.getWidth(prefix, 6f);
            Fonts.BOLD.draw(prefix, getX() + width - prefixWidth - 8, currentY + 1, 6f, prefixColorAlpha);

            int rowWidth = (int)(Fonts.BOLD.getWidth(exampleName, 6f) + prefixWidth + 30);
            maxWidth = Math.max(rowWidth, maxWidth);
        } else {
            for (Map.Entry<PlayerListEntry, Animation> staff : staffMap.entrySet()) {
                PlayerListEntry player = staff.getKey();
                if (player == null) continue;

                String name = player.getProfile().name();
                float animation = staff.getValue().getOutput().floatValue();
                if (animation <= 0.01f) continue;

                // Get visibility status
                boolean isVisible = playerList.stream()
                        .anyMatch(p -> p.getProfile().name().equals(name));

                PlayerListEntry renderEntry = isVisible ?
                        playerList.stream()
                                .filter(p -> p.getProfile().name().equals(name))
                                .findFirst()
                                .orElse(player) : player;

                String displayName = renderEntry.getDisplayName() != null ?
                        renderEntry.getDisplayName().getString() : name;

                // Extract prefix
                final String prefix = CHAR_TO_NAME.entrySet().stream()
                        .filter(e -> displayName.contains(e.getKey()))
                        .map(Map.Entry::getValue)
                        .findFirst()
                        .orElse("Vanish");

                int prefixColor = PREFIX_COLORS.getOrDefault(prefix, new Color(255, 0, 0, 255).getRGB());

                // Get skin
                Identifier skinTexture = renderEntry.getSkinTextures().body().texturePath();
                int textColor = ColorUtil.applyAlpha(-1, (int)(alpha * animation));
                int prefixColorAlpha = ColorUtil.applyAlpha(prefixColor, (int)(alpha * animation));

                // Draw face
                Render2D.texture(skinTexture, getX() + 4, currentY - 1, 9, 9,
                        8f/64f, 8f/64f, 16f/64f, 16f/64f, textColor, 0, 2);

                // Divider
                Render2D.rect(getX() + 16, currentY, 0.5f, 7,
                        ColorUtil.applyAlpha(0xFF666666, (int)(alpha * animation * 0.5f)), 0);

                // Name
                Fonts.BOLD.draw(name, getX() + 20, currentY + 1, 6f, textColor);

                // Prefix
                float prefixWidth = Fonts.BOLD.getWidth(prefix, 6f);
                Fonts.BOLD.draw(prefix, getX() + width - prefixWidth - 8, currentY + 1, 6f, prefixColorAlpha);

                float nameWidth = Fonts.BOLD.getWidth(name, 6f);
                int rowWidth = (int)(nameWidth + prefixWidth + 35);
                maxWidth = Math.max(rowWidth, maxWidth);

                currentY += rowHeight * animation;
            }
        }

        setWidth(Math.max(100, maxWidth + 15));
        setHeight((int)(listY + listHeight + 5 - getY()));
    }
}
