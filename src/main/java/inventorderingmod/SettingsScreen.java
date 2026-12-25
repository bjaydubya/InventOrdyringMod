package inventorderingmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A tab for each inventory row, with nine text boxes for its slots and beside them every item that matches the box being
 * typed in. The last tab is for chests.
 */
public final class SettingsScreen extends Screen {
    /** As they are on the inventory screen. {@link LayoutConfig#ROWS} is the order they choose items in, hotbar first. */
    private static final List<String> TABS = List.of("top", "middle", "bottom", "hotbar", "chests");
    static final String CHESTS = "chests";
    private static final String FITS = "inventorderingmod.slot.fits";
    private static final int WIDTH = 410;
    private static final int LIST_LEFT = 210;
    private static final int TOP = 40;
    private static final int LINE = 18;
    private static final int LAYOUTS_TOP = TOP + 48;
    /** The line above each group of sorting methods. */
    private static final int HEADING = 12;
    private static final int GROUP_WIDTH = (WIDTH - 8) / 3;
    /** So that the help doesn't cover the other buttons while clicking around. */
    private static final Duration HELP_DELAY = Duration.ofMillis(400);
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int RED = 0xFFFF6060;

    private final Screen parent;
    /** What each slot's box says, by row and then column from 0. Nothing is stored until Save. */
    private final Map<String, String[]> texts = new TreeMap<>();
    private final ChestOptions chests = ChestOptions.current().copy();
    private final List<EditBox> boxes = new ArrayList<>();
    private ItemSearch search;
    private List<ItemSearch.Entry> found = List.of();
    private String row;
    private int column;
    /** The whole box is selected and the mouse hasn't placed the cursor yet. */
    private boolean untouched;
    private int highlighted;
    private int firstShown;
    private Button save;
    private boolean failed;
    /** What to say when nothing in the list matches the box. */
    private String hint = FITS;

    public SettingsScreen(Screen parent) {
        this(parent, "hotbar");
    }

    SettingsScreen(Screen parent, String tab) {
        super(Component.literal("InventOrdyringMod"));
        this.parent = parent;
        row = tab;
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
                    .bounds(left() + i * 82, 20, 80, 16).build());
            tab.active = !name.equals(row);
        }
        int bottom = height - 22;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(left() + LIST_LEFT, bottom, 98, 18).build());
        save = addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.save"), button -> save())
                .bounds(left() + LIST_LEFT + 102, bottom, 98, 18).build());
        if (row.equals(CHESTS)) {
            addChestOptions();
        } else {
            addBoxes(bottom);
        }
        refresh();
    }

    private void addChestOptions() {
        for (ChestKind kind : ChestKind.values()) {
            addRenderableWidget(Checkbox.builder(Component.translatable(kind.translationKey()), font)
                    .pos(left() + 2 + kind.ordinal() * 102, TOP + 13).selected(chests.allows(kind))
                    .onValueChange((box, checked) -> chests.containers().put(kind.id(), checked)).build());
        }
        for (ChestLayout.Group group : ChestLayout.Group.values()) {
            List<ChestLayout> layouts = group.layouts();
            int line = Math.min(20, (height - 26 - LAYOUTS_TOP - HEADING) / layouts.size());
            for (int i = 0; i < layouts.size(); i++) {
                addLayout(layouts.get(i), groupLeft(group), LAYOUTS_TOP + HEADING + i * line, line - 1);
            }
        }
    }

    private void addLayout(ChestLayout layout, int x, int y, int buttonHeight) {
        int place = chests.place(layout);
        Component name = Component.translatable(layout.shortKey());
        Component help = Component.translatable(layout.translationKey()).append("\n")
                .append(Component.translatable(layout.helpKey()).withStyle(ChatFormatting.GRAY));
        Button button = addRenderableWidget(Button.builder(place == 0 ? name
                        : Component.literal(place + ".  ").append(name).withStyle(ChatFormatting.YELLOW), pressed -> {
                    chests.toggle(layout);
                    rebuildWidgets();
                })
                .bounds(x, y, GROUP_WIDTH, buttonHeight).tooltip(Tooltip.create(help)).build());
        button.setTooltipDelay(HELP_DELAY);
        button.active = place > 0 || chests.layouts().size() < ChestOptions.MOST_LAYOUTS;
    }

    private int groupLeft(ChestLayout.Group group) {
        return left() + group.ordinal() * (GROUP_WIDTH + 4);
    }

    private void addBoxes(int bottom) {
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
                box.setTextColor(isValid(text) ? WHITE : RED);
                refresh();
            });
            box.setTextColor(isValid(box.getValue()) ? WHITE : RED);
            boxes.add(addRenderableWidget(box));
            addRenderableWidget(Button.builder(Component.literal("x"), button -> {
                box.setValue("");
                choose(slot);
            }).bounds(left() + 185, y, 16, 16).build());
        }
        Button copy = addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.copy_row"), button -> copyRow())
                .bounds(left() + LIST_LEFT, 2, WIDTH - LIST_LEFT, 16).build());
        copy.active = minecraft.player != null;
        addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.clear_row"), button -> clear(List.of(row)))
                .bounds(left(), bottom, 98, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("inventorderingmod.clear_all"), button -> clear(LayoutConfig.ROWS))
                .bounds(left() + 102, bottom, 98, 18).build());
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
        if (!boxes.isEmpty()) {
            choose(column);
        }
    }

    /** Lists what matches the current box, and allows saving only without mistakes. */
    private void refresh() {
        String text = boxes.isEmpty() ? "" : texts.get(row)[column];
        found = boxes.isEmpty() ? List.of() : search.find(text);
        boolean itemKnown = LayoutConfig.Pin.parse("hotbar", 1, text).filter(pin -> Category.isKnown(pin.item())).isPresent();
        hint = isValid(text) ? FITS : "inventorderingmod.slot." + (itemKnown ? "enchantment" : "unknown");
        highlighted = 0;
        firstShown = 0;
        save.active = firstMistake() == null && offersSomething();
    }

    private boolean offersSomething() {
        return !chests.layouts().isEmpty();
    }

    private boolean isValid(String text) {
        return LayoutConfig.isValid(text, minecraft.player == null ? null : minecraft.player.connection.registryAccess());
    }

    private String firstMistake() {
        return LayoutConfig.ROWS.stream().flatMap(name -> Arrays.stream(texts.get(name)))
                .filter(text -> !isValid(text)).findFirst().orElse(null);
    }

    private void pick(int index) {
        if (index < found.size()) {
            boxes.get(column).setValue(found.get(index).text());
            choose(column);
        }
    }

    private void save() {
        if (firstMistake() != null || !offersSomething()) {
            return;
        }
        List<LayoutConfig.Pin> pins = new ArrayList<>();
        for (String name : LayoutConfig.ROWS) {
            for (int i = 0; i < 9; i++) {
                LayoutConfig.Pin.parse(name, i + 1, texts.get(name)[i]).ifPresent(pins::add);
            }
        }
        // If either fails, stay open so that nothing has to be typed again.
        failed = !(new LayoutConfig(List.copyOf(pins)).save() && chests.save());
        if (!failed) {
            onClose();
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (boxes.isEmpty()) {
            return super.keyPressed(event);
        }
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
        if (boxes.isEmpty()) {
            return super.mouseClicked(event, doubled);
        }
        int line = lineAt(event.x(), event.y());
        if (line >= 0) {
            pick(line);
            return true;
        }
        boolean first = untouched;
        int before = column;
        boolean used = super.mouseClicked(event, doubled);
        if (boxes.isEmpty()) {
            return used; // That click opened the tab without boxes.
        }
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
    public void extractRenderState(GuiGraphicsExtractor context) {
        super.extractRenderState(context);
        context.text(font, failed ? Component.translatable("inventorderingmod.save.failed") : title, left() + 2, 7, failed ? RED : WHITE);
        if (boxes.isEmpty()) {
            context.text(font, Component.translatable("inventorderingmod.kinds"), left() + 2, TOP + 2, GRAY);
            context.text(font, Component.translatable(offersSomething() ? "inventorderingmod.layouts" : "inventorderingmod.layouts.none"),
                    left() + 2, LAYOUTS_TOP - 11, offersSomething() ? GRAY : RED);
            for (ChestLayout.Group group : ChestLayout.Group.values()) {
                context.centeredText(font, Component.translatable(group.translationKey()), groupLeft(group) + GROUP_WIDTH / 2, LAYOUTS_TOP + 2, WHITE);
            }
            return;
        }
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
        int hovered = lineAt(context.mouseX(), context.mouseY());
        for (int i = firstShown; i < Math.min(found.size(), firstShown + shownLines()); i++) {
            int y = TOP + (i - firstShown) * LINE;
            if (i == hovered || i == highlighted) {
                context.fill(x, y, left() + WIDTH, y + LINE, i == hovered ? 0x60FFFFFF : 0x30FFFFFF);
            }
            context.fakeItem(found.get(i).icon(), x + 2, y + 1);
            context.text(font, font.plainSubstrByWidth(found.get(i).name(), WIDTH - LIST_LEFT - 26), x + 22, y + 5, WHITE);
        }
        if (found.isEmpty()) {
            context.text(font, Component.translatable(hint), x + 6, TOP + 6, hint.equals(FITS) ? GRAY : RED);
        }
    }
}
