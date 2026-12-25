package love.panel;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;

import java.io.IOException;
import java.util.Locale;

/**
 * Панель. Все действия выполняются обычными командами Minecraft,
 * поэтому права проверяет сам сервер: обойти их мод не может.
 */
public class PanelScreen extends Screen {
    private static final Identifier STONE = Identifier.withDefaultNamespace("textures/block/stone.png");
    private static final int W = 316;
    private static final int H = 188;
    private int age;

    public PanelScreen() {
        super(Component.literal("Панель любимого"));
    }

    @Override
    protected void init() {
        int left = (width - W) / 2 + 6;
        int top = (height - H) / 2 + 26;
        add(left, top, 0, 0, "Сделать день", () -> run("time", "time set day", "Наступил день"));
        add(left, top, 1, 0, "Сделать ночь", () -> run("time", "time set night", "Наступила ночь"));
        add(left, top, 0, 1, "Установить утро", () -> run("time", "time set 23000", "Рассвет"));
        add(left, top, 1, 1, "Установить вечер", () -> run("time", "time set 12000", "Вечер"));
        add(left, top, 0, 2, "Сохранить Домик", this::saveHome);
        add(left, top, 1, 2, "ТП к Домику", () -> teleport(Slots.HOME, "Домик"));
        add(left, top, 0, 3, "Сохранить Позицию", () -> save(Slots.SPOT, "Позиция"));
        add(left, top, 1, 3, "ТП к Позиции", () -> teleport(Slots.SPOT, "Позиция"));
        add(left, top, 0, 4, "Выживание", () -> run("gamemode", "gamemode survival", "Режим выживания"));
        add(left, top, 1, 4, "Креатив", () -> run("gamemode", "gamemode creative", "Режим креатива"));
        add(left, top, 0, 5, "Очистить инвентарь", () -> confirm("Очистить инвентарь?",
                "Все предметы будут удалены безвозвратно.",
                () -> run("clear", "clear @s", "Инвентарь очищен")));
        add(left, top, 1, 5, "🎁 Подарок от любимого", () -> run("give",
                "give @s minecraft:pink_tulip 1", "♥ Маленький подарок от любимого!"));
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                .bounds((width - 150) / 2, top + 6 * 22 + 4, 150, 20).build());
    }

    private void add(int left, int top, int col, int row, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(left + col * 154, top + row * 22, 150, 20).build());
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
                confirm("Перезаписать Домик?", "Старые координаты дома будут заменены.",
                        () -> save(Slots.HOME, "Домик"));
            } else {
                save(Slots.HOME, "Домик");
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
            notify(risky ? name + " сохранён(а), но вы не стоите на земле: ТП туда может быть опасным"
                    : name + ": координаты сохранены");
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
            notify("Слот «" + name + "» пуст: сначала сохраните его");
            return;
        }
        if (!allowed("execute")) return;
        String command = String.format(Locale.ROOT, "execute in %s run tp @s %.3f %.3f %.3f %.1f %.1f",
                pos.dimension(), pos.x(), pos.y(), pos.z(), pos.yaw(), pos.pitch());
        Runnable go = () -> {
            minecraft.player.connection.sendCommand(command);
            notify("Телепортация: " + name);
            minecraft.setScreen(null);
        };
        if (looksDangerous(pos)) {
            confirm("Там может быть опасно", "Всё равно телепортироваться?", go);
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

    /** Каменный фон без размытия: мир за панелью остаётся виден. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = (width - W) / 2;
        int top = (height - H) / 2;
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF000000);
        for (int x = 0; x < W; x += 16) {
            for (int y = 0; y < H; y += 16) {
                g.blit(RenderPipelines.GUI_TEXTURED, STONE, left + x, top + y, 0, 0,
                        Math.min(16, W - x), Math.min(16, H - y), 16, 16);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, (height - H) / 2 + 9, 0xFFFFFFFF);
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
