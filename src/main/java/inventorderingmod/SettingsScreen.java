package inventorderingmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Nine text boxes for the slots of one row, and beside them every item that matches the box being typed in. */
public final class SettingsScreen extends Screen {
    /** As they are on the inventory screen. {@link LayoutConfig#ROWS} is the order they choose items in, hotbar first. */
    private static final List<String> TABS = List.of("top", "middle", "bottom", "hotbar");
    private static final int WIDTH = 410;
    private static final int LIST_LEFT = 210;
    private static final int TOP = 40;
    private static final int LINE = 18;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int RED = 0xFFFF6060;

    private final Screen parent;
    /** What each slot's box says, by row and then column from 0. Nothing is stored until Save. */
    private final Map<String, String[]> texts = new TreeMap<>();
    private final List<EditBox> boxes = new ArrayList<>();
    private ItemSearch search;
    private List<ItemSearch.Entry> found = List.of();
    private String row = "hotbar";
    private int column;
    /** The whole box is selected and the mouse hasn't placed the cursor yet. */
    private boolean untouched;
    private int highlighted;
    private int firstShown;
    private Button save;

    public SettingsScreen(Screen parent) {
        super(Component.literal("InventOrdyringMod"));
        this.parent = parent;
        LayoutConfig config = LayoutConfig.load();
        for (String name : LayoutConfig.ROWS) {
            String[] line = new String[9];
            for (int i = 0; i < 9; i++) {
                line[i] = config.textAt(name, i + 1);
            }
            texts.put(name, line);
        }
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int lineHeight() {
        return Math.min(22, (height - TOP - 28) / 9);
    }

    private int listBottom() {
        return TOP + shownLines() * LINE;
    }

    private int shownLines() {
        return (height - TOP - 28) / LINE;
    }

    @Override
    protected void init() {
        if (search == null) {
            search = new ItemSearch(minecraft.player == null ? Map.of() : CreativeOrder.read(
                    minecraft.player.connection.enabledFeatures(), minecraft.player.connection.registryAccess()));
        }
        boxes.clear();
        for (int i = 0; i < TABS.size(); i++) {
            String name = TABS.get(i);
            Button tab = addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.row." + name), button -> show(name))
                    .bounds(left() + i * 103, 20, 101, 16).build());
            tab.active = !name.equals(row);
        }
        for (int i = 0; i < 9; i++) {
            int slot = i;
            int y = TOP + i * lineHeight();
            EditBox box = new EditBox(font, left() + 32, y, 150, 16, Component.translatable("inventorderingmod.slot", i + 1));
            box.setMaxLength(100);
            box.setValue(texts.get(row)[i]);
            box.moveCursorToStart(false);
            box.setHint(Component.translatable("inventorderingmod.slot.blank").withColor(0x707070));
            box.setResponder(text -> {
                texts.get(row)[slot] = text;
                box.setTextColor(LayoutConfig.isValid(text) ? WHITE : RED);
                refresh();
            });
            box.setTextColor(LayoutConfig.isValid(box.getValue()) ? WHITE : RED);
            boxes.add(addRenderableWidget(box));
            addRenderableWidget(Button.builder(Component.literal("x"), button -> {
                box.setValue("");
                choose(slot);
            }).bounds(left() + 185, y, 16, 16).build());
        }
        Button copy = addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.copy_row"), button -> copyRow())
                .bounds(left() + LIST_LEFT, 2, WIDTH - LIST_LEFT, 16).build());
        copy.active = minecraft.player != null;
        int y = height - 22;
        addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.clear_row"), button -> clear(List.of(row)))
                .bounds(left(), y, 98, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.clear_all"), button -> clear(LayoutConfig.ROWS))
                .bounds(left() + 102, y, 98, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(left() + LIST_LEFT, y, 98, 18).build());
        save = addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.save"), button -> save())
                .bounds(left() + LIST_LEFT + 102, y, 98, 18).build());
        choose(column);
    }

    private void show(String name) {
        row = name;
        column = 0;
        rebuildWidgets();
    }

    /** Fills this row's boxes with what the player has there now. Still needs Save. */
    private void copyRow() {
        for (int i = 0; i < 9; i++) {
            int slot = new LayoutConfig.Pin(row, i + 1, "", null).inventorySlot();
            texts.get(row)[i] = Category.describe(minecraft.player.getInventory().getItem(slot), texts.get(row)[i]);
        }
        rebuildWidgets();
    }

    private void clear(List<String> rows) {
        for (String name : rows) {
            Arrays.fill(texts.get(name), "");
        }
        rebuildWidgets();
    }

    private void choose(int slot) {
        column = slot;
        setFocused(boxes.get(slot));
        selectAll();
        refresh();
    }

    /** So that typing replaces what was there. */
    private void selectAll() {
        for (EditBox box : boxes) {
            box.setHighlightPos(box.getCursorPosition());
        }
        untouched = true;
        boxes.get(column).moveCursorToEnd(false);
        boxes.get(column).setHighlightPos(0);
    }

    @Override
    protected void setInitialFocus() {
        choose(column);
    }

    /** Lists what matches the current box. */
    private void refresh() {
        String text = texts.get(row)[column];
        found = search.find(text);
        highlighted = 0;
        firstShown = 0;
        if (save != null) {
            save.active = firstMistake() == null;
        }
    }

    private String firstMistake() {
        return LayoutConfig.ROWS.stream().flatMap(name -> Arrays.stream(texts.get(name)))
                .filter(text -> !LayoutConfig.isValid(text)).findFirst().orElse(null);
    }

    private void pick(int index) {
        if (index < found.size()) {
            boxes.get(column).setValue(found.get(index).text());
            choose(column);
        }
    }

    private void save() {
        if (firstMistake() != null) {
            return;
        }
        List<LayoutConfig.Pin> pins = new ArrayList<>();
        for (String name : LayoutConfig.ROWS) {
            for (int i = 0; i < 9; i++) {
                LayoutConfig.Pin.parse(name, i + 1, texts.get(name)[i]).ifPresent(pins::add);
            }
        }
        new LayoutConfig(List.copyOf(pins)).save();
        onClose();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_DOWN -> highlight(highlighted + 1);
            case InputConstants.KEY_UP -> highlight(highlighted - 1);
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (!(getFocused() instanceof EditBox)) {
                    return super.keyPressed(event);
                }
                pick(highlighted);
            }
            case InputConstants.KEY_TAB -> choose(Math.floorMod(column + (event.hasShiftDown() ? -1 : 1), 9));
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    private void highlight(int index) {
        highlighted = Math.clamp(index, 0, Math.max(0, found.size() - 1));
        firstShown = Math.clamp(firstShown, Math.max(0, highlighted - shownLines() + 1), highlighted);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int line = lineAt(event.x(), event.y());
        if (line >= 0) {
            pick(line);
            return true;
        }
        boolean first = untouched;
        int before = column;
        boolean used = super.mouseClicked(event, doubled);
        followFocus();
        if (column == before && getFocused() == boxes.get(column)) {
            // The first click selects the text, and the next one places the cursor.
            if (first) {
                selectAll();
            }
            untouched = false;
        }
        return used;
    }

    /** Clicking into another box makes that the one being edited. */
    private void followFocus() {
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).isFocused() && i != column) {
                column = i;
                selectAll();
                refresh();
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < left() + LIST_LEFT) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        firstShown = Math.clamp(firstShown - (int) Math.signum(scrollY) * 3, 0, Math.max(0, found.size() - shownLines()));
        return true;
    }

    /** The place in the found items under the mouse, or -1. */
    private int lineAt(double mouseX, double mouseY) {
        if (mouseX < left() + LIST_LEFT || mouseX >= left() + WIDTH || mouseY < TOP || mouseY >= listBottom()) {
            return -1;
        }
        int line = firstShown + (int) (mouseY - TOP) / LINE;
        return line < found.size() ? line : -1;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.extractRenderState(context, mouseX, mouseY, deltaTicks);
        context.text(font, title, left() + 2, 7, WHITE);
        for (int i = 0; i < 9; i++) {
            int y = TOP + i * lineHeight();
            context.text(font, String.valueOf(i + 1), left() + 2, y + 4, i == column ? WHITE : GRAY);
            ItemStack icon = search.icon(texts.get(row)[i]);
            if (!icon.isEmpty()) {
                context.fakeItem(icon, left() + 12, y);
            }
        }

        int x = left() + LIST_LEFT;
        context.fill(x, TOP, left() + WIDTH, listBottom(), 0xC0000000);
        int hovered = lineAt(mouseX, mouseY);
        for (int i = firstShown; i < Math.min(found.size(), firstShown + shownLines()); i++) {
            int y = TOP + (i - firstShown) * LINE;
            if (i == hovered || i == highlighted) {
                context.fill(x, y, left() + WIDTH, y + LINE, i == hovered ? 0x60FFFFFF : 0x30FFFFFF);
            }
            context.fakeItem(found.get(i).icon(), x + 2, y + 1);
            context.text(font, font.plainSubstrByWidth(found.get(i).name(), WIDTH - LIST_LEFT - 26), x + 22, y + 5, WHITE);
        }
        if (found.isEmpty()) {
            context.text(font, Component.translatable("inventorderingmod.slot.unknown"), x + 6, TOP + 6, RED);
        }
    }
}
