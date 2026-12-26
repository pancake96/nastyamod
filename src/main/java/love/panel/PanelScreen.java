package love.panel;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Панель. Все действия выполняются обычными командами Minecraft,
 * поэтому права проверяет сам сервер: обойти их мод не может.
 */
public class PanelScreen extends Screen {
    private static final int W = 316;
    private static final int H = 232;
    private int age;
    private final List<AbstractWidget> buttons = new ArrayList<>();

    public PanelScreen() {
        super(Component.literal("Панель любимого"));
    }

    @Override
    protected void init() {
        buttons.clear();
        int left = (width - W) / 2 + 6;
        int top = (height - H) / 2 + 26;
        add(left, top, 0, 0, "Сделать солнышко", () -> run("time", "time set day", "Солнышко выглянуло ♥"));
        add(left, top, 1, 0, "Сделать ночку", () -> run("time", "time set night", "Ночка пришла ♥"));
        add(left, top, 0, 1, "Хочу рассветик", () -> run("time", "time set 23000", "Доброе утречко ♥"));
        add(left, top, 1, 1, "Хочу закатик", () -> run("time", "time set 12000", "Красивый закатик ♥"));
        add(left, top, 0, 2, "Поставить домик", this::saveHome);
        add(left, top, 1, 2, "Тп к домику", () -> teleport(Slots.HOME, "домик"));
        add(left, top, 0, 3, "Запомнить местечко", () -> save(Slots.SPOT, "местечко"));
        add(left, top, 1, 3, "Тп к местечку", () -> teleport(Slots.SPOT, "местечко"));
        add(left, top, 0, 4, "Выживашка", () -> run("gamemode", "gamemode survival", "Теперь выживашка ♥"));
        add(left, top, 1, 4, "Креативчик", () -> run("gamemode", "gamemode creative", "Теперь креативчик ♥"));
        add(left, top, 0, 5, "Убрать фигню", () -> confirm("Убрать фигню?",
                "Булыжник, земля, гравий и прочие камни пропадут навсегда.",
                this::removeJunk));
        add(left, top, 1, 5, "🎁 Подарок от любимого", () -> run("give",
                "give @s minecraft:pink_tulip 1", "♥ Маленький подарок от любимого!"));
        add(left, top, 0, 6, "Убить злюк", this::killBaddies);
        add(left, top, 1, 6, "Кошачьи глазки", this::catEyes);
        add((width - 150) / 2, top, 0, 7, "Тучки, кыш!",
                () -> run("weather", "weather clear 1000000", "Тучки убежали, бояться нечего ♥"));
        buttons.add(addRenderableWidget(Button.builder(Component.literal("Пока-пока ♥"), b -> onClose())
                .bounds((width - 150) / 2, top + 8 * 22 + 4, 150, 20).build()));
    }

    private void add(int left, int top, int col, int row, String label, Runnable action) {
        buttons.add(addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(left + col * 154, top + row * 22, 150, 20).build()));
    }

    private void notify(String text) {
        minecraft.gui.setOverlayMessage(Component.literal(text), false);
    }

    /** Дерево команд на клиенте содержит только разрешённые игроку команды. */
    private boolean allowed(String command) {
        if (minecraft.player.connection.getCommands().getRoot().getChild(command) != null) return true;
        notify("Нет прав: включите читы или получите разрешение сервера");
        return false;
    }

    private void run(String root, String command, String message) {
        if (!allowed(root)) return;
        minecraft.player.connection.sendCommand(command);
        notify(message);
        minecraft.setScreen(null);
    }

    /** Враждебные мобы в радиусе 32 блоков. Мобов с именем не трогаем. */
    private void killBaddies() {
        if (!allowed("kill")) return;
        List<String> targets = new ArrayList<>();
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (e instanceof Enemy && e.isAlive() && !e.hasCustomName()
                    && e.distanceToSqr(minecraft.player) <= 32 * 32) {
                targets.add(e.getStringUUID());
            }
        }
        for (String id : targets) {
            minecraft.player.connection.sendCommand("kill " + id);
        }
        notify(targets.isEmpty() ? "Злюк рядом нет ♥" : "Злюки прогнаны: " + targets.size() + " ♥");
        minecraft.setScreen(null);
    }

    /** Ночное зрение: повторное нажатие выключает. */
    private void catEyes() {
        if (minecraft.player.hasEffect(MobEffects.NIGHT_VISION)) {
            run("effect", "effect clear @s minecraft:night_vision", "Глазки снова обычные");
        } else {
            run("effect", "effect give @s minecraft:night_vision infinite 0 true", "Кошачьи глазки включены ♥");
        }
    }

    /** Удаляет только мусор из списка. Всё остальное остаётся. */
    private void removeJunk() {
        if (!allowed("clear")) return;
        List<Item> junk = List.of(Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.STONE, Items.DEEPSLATE,
                Items.DIRT, Items.COARSE_DIRT, Items.GRAVEL, Items.ANDESITE, Items.DIORITE, Items.GRANITE,
                Items.TUFF, Items.NETHERRACK);
        var inventory = minecraft.player.getInventory();
        int removed = 0;
        for (Item item : junk) {
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (inventory.getItem(i).is(item)) {
                    minecraft.player.connection.sendCommand("clear @s " + BuiltInRegistries.ITEM.getKey(item));
                    removed++;
                    break;
                }
            }
        }
        notify(removed == 0 ? "Фигни нет, сумочка чистая ♥" : "Фигню убрали ♥");
        minecraft.setScreen(null);
    }

    private void confirm(String title, String text, Runnable yes) {
        minecraft.setScreen(new ConfirmScreen(ok -> {
            minecraft.setScreen(this);
            if (ok) yes.run();
        }, Component.literal(title), Component.literal(text)) {
            @Override
            public boolean isPauseScreen() {
                return false;
            }
        });
    }

    private void saveHome() {
        try {
            if (Slots.load(Slots.HOME) != null) {
                confirm("Переехать в новый домик?", "Старый домик забудется.",
                        () -> save(Slots.HOME, "домик"));
            } else {
                save(Slots.HOME, "домик");
            }
        } catch (IOException e) {
            notify("Не удалось прочитать файл координат");
        }
    }

    private void save(String slot, String name) {
        var p = minecraft.player;
        boolean risky = p.isInLava() || !p.onGround();
        try {
            Slots.save(slot, new Slots.Pos(p.level().dimension().identifier().toString(),
                    p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
            notify(risky ? "Запомнила " + name + ", но ты не на земле: там может быть опасно"
                    : "Запомнила " + name + " ♥");
            minecraft.setScreen(null);
        } catch (IOException e) {
            notify("Ошибка: координаты не сохранены");
        }
    }

    private void teleport(String slot, String name) {
        Slots.Pos pos;
        try {
            pos = Slots.load(slot);
        } catch (IOException e) {
            notify("Не удалось прочитать файл координат");
            return;
        }
        if (pos == null) {
            notify("Ой, тут пока пусто! Сначала сохрани " + name);
            return;
        }
        if (!allowed("execute")) return;
        String command = String.format(Locale.ROOT, "execute in %s run tp @s %.3f %.3f %.3f %.1f %.1f",
                pos.dimension(), pos.x(), pos.y(), pos.z(), pos.yaw(), pos.pitch());
        Runnable go = () -> {
            minecraft.player.connection.sendCommand(command);
            notify("Летим! Тп: " + name + " ♥");
            minecraft.setScreen(null);
        };
        if (looksDangerous(pos)) {
            confirm("Ой, там может быть опасно!", "Всё равно тпшиться?", go);
        } else {
            go.run();
        }
    }

    /** Проверить можно только прогруженные блоки в текущем измерении. */
    private boolean looksDangerous(Slots.Pos pos) {
        var level = minecraft.level;
        if (!level.dimension().identifier().toString().equals(pos.dimension())) return false;
        BlockPos feet = BlockPos.containing(pos.x(), pos.y(), pos.z());
        if (!level.hasChunkAt(feet)) return false;
        BlockPos head = feet.above();
        BlockPos below = feet.below();
        return level.getFluidState(feet).is(FluidTags.LAVA)
                || level.getFluidState(below).is(FluidTags.LAVA)
                || level.getBlockState(head).isSuffocating(level, head)
                || level.getBlockState(below).isAir();
    }

    /** Розовый фон с закруглёнными углами: мир за панелью остаётся виден. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = (width - W) / 2;
        int top = (height - H) / 2;
        rounded(g, left - 3, top - 3, W + 6, H + 6, 0xFFE0568F);
        rounded(g, left - 1, top - 1, W + 2, H + 2, 0xFFFFFFFF);
        rounded(g, left + 1, top + 1, W - 2, H - 2, 0xFFFFD6E7);
    }

    /** Кнопки Minecraft ловят нажатия, а поверх них рисуются розовые. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        for (AbstractWidget w : buttons) {
            boolean hover = w.isHoveredOrFocused();
            rounded(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), hover ? 0xFFFFFFFF : 0xFFE0568F);
            rounded(g, w.getX() + 1, w.getY() + 1, w.getWidth() - 2, w.getHeight() - 2,
                    hover ? 0xFFFF5FA2 : 0xFFF48FB8);
            g.drawCenteredString(font, w.getMessage(), w.getX() + w.getWidth() / 2, w.getY() + 6, 0xFFFFFFFF);
        }
        int left = (width - W) / 2;
        int top = (height - H) / 2;
        g.drawCenteredString(font, "♥ Панель любимого ♥", width / 2, top + 9, 0xFFC2185B);
        ItemStack tulip = new ItemStack(Items.PINK_TULIP);
        g.renderItem(tulip, left + 8, top + 4);
        g.renderItem(tulip, left + W - 24, top + 4);
        heart(g, left + 40, top + 9);
        heart(g, left + W - 47, top + 9);
        heart(g, left + 30, top + H - 26);
        heart(g, left + W - 37, top + H - 26);
    }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
    }

    /** Пиксельное сердечко 7x6. */
    private static void heart(GuiGraphics g, int x, int y) {
        int c = 0xFFFF4F93;
        g.fill(x + 1, y, x + 3, y + 1, c);
        g.fill(x + 4, y, x + 6, y + 1, c);
        g.fill(x, y + 1, x + 7, y + 3, c);
        g.fill(x + 1, y + 3, x + 6, y + 4, c);
        g.fill(x + 2, y + 4, x + 5, y + 5, c);
        g.fill(x + 3, y + 5, x + 4, y + 6, c);
    }

    @Override
    public void tick() {
        age++;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        var key = LyubimayaPanel.ClientEvents.openKey;
        if (key != null && key.matches(event)) {
            if (age > 10) onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
