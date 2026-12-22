package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * In-game editor for config/bwinfohud/aliases.txt.
 *
 * The death summary sub-screen style is reused here: plain vanilla buttons and
 * dark text fields, no custom textures, so it stays readable in every GUI scale.
 */
public class GuiAliasSettings extends GuiScreen {

    private static final int BTN_BACK = 0;
    private static final int BTN_TYPE = 1;
    private static final int BTN_ADD = 2;
    private static final int BTN_PREV = 10;
    private static final int BTN_NEXT = 11;
    private static final int BTN_COPY = 12;
    private static final int BTN_IMPORT = 13;
    private static final int BTN_DELETE_BASE = 100;

    private final GuiScreen parent;

    private UpgradeParser.Type selectedType = UpgradeParser.Type.PROTECTION;
    private UpgradeAliases.Entry editingEntry;
    private PlaceholderTextField aliasField;
    private PlaceholderTextField levelField;
    private GuiButton btnType;
    private GuiButton btnAdd;
    private GuiButton btnPrev;
    private GuiButton btnNext;
    private GuiButton btnCopy;
    private GuiButton btnImport;
    private GuiButton btnBack;

    private final List<GuiButton> rowButtons = new ArrayList<GuiButton>();
    private final List<UpgradeAliases.Entry> rowEntries = new ArrayList<UpgradeAliases.Entry>();

    private int page;
    private int pageCount = 1;
    private int visibleRows = 5;
    private int formLeft;
    private int formWidth;
    private int formTop;
    private int listLeft;
    private int listTop;
    private int listHeaderY;
    private int statusY;
    private int pageBarY;
    private int aliasX;
    private int aliasY;
    private int levelX;
    private int levelY;
    private int levelWidth = 100;
    private int fieldWidth;
    private int deleteWidth = 44;

    private String statusText = "";

    public GuiAliasSettings(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        rowButtons.clear();
        rowEntries.clear();

        formWidth = Math.max(200, Math.min(360, width - 30));
        formLeft = width / 2 - formWidth / 2;
        visibleRows = Math.max(1, Math.min(5, (height - 46 - 177) / 22));
        int blockHeight = 177 + visibleRows * 22;
        formTop = Math.max(44, Math.min(58, (height - blockHeight) / 2));
        if (formTop + blockHeight > height - 4) {
            formTop = Math.max(40, height - 4 - blockHeight);
        }

        int halfGap = 4;
        int halfWidth = (formWidth - halfGap) / 2;
        int rightLeft = formLeft + formWidth - halfWidth;
        listLeft = formLeft;
        statusY = formTop + 75;
        listHeaderY = formTop + 91;
        listTop = formTop + 105;
        pageBarY = listTop + visibleRows * 22 + 4;
        int actionsY = pageBarY + 24;

        int navWidth = Math.max(54, Math.min(76, (formWidth - 56) / 2));
        int backY = actionsY + 24;
        fieldWidth = formWidth;
        levelWidth = halfWidth;
        aliasX = formLeft;
        aliasY = formTop + 25;
        levelX = rightLeft;
        levelY = formTop + 1;
        deleteWidth = Math.max(42,
                fontRendererObj.getStringWidth(I18n.format("bwinfohud.gui.aliases.delete")) + 12);

        aliasField = new PlaceholderTextField(201, fontRendererObj, aliasX, aliasY, formWidth, 18);
        aliasField.setMaxStringLength(64);
        aliasField.setCanLoseFocus(true);
        aliasField.setPlaceholder(I18n.format("bwinfohud.gui.aliases.alias.placeholder"), formWidth - 8);
        levelField = new PlaceholderTextField(202, fontRendererObj, levelX, levelY, halfWidth, 18);
        levelField.setMaxStringLength(2);
        levelField.setCanLoseFocus(true);
        levelField.setPlaceholder(I18n.format("bwinfohud.gui.aliases.level.placeholder"), halfWidth - 8);

        btnType = new GuiButton(BTN_TYPE, formLeft, formTop, halfWidth, 20, "");
        btnAdd = new GuiButton(BTN_ADD, formLeft, formTop + 49, formWidth, 20,
                I18n.format("bwinfohud.gui.aliases.add"));
        btnPrev = new GuiButton(BTN_PREV, formLeft, pageBarY, navWidth, 20,
                I18n.format("bwinfohud.gui.aliases.prev"));
        btnNext = new GuiButton(BTN_NEXT, formLeft + formWidth - navWidth, pageBarY, navWidth, 20,
                I18n.format("bwinfohud.gui.aliases.next"));
        int actionWidth = (formWidth - halfGap) / 2;
        int actionRightLeft = formLeft + formWidth - actionWidth;
        btnCopy = new GuiButton(BTN_COPY, formLeft, actionsY, actionWidth, 20,
                I18n.format("bwinfohud.gui.aliases.copy"));
        btnImport = new GuiButton(BTN_IMPORT, actionRightLeft, actionsY, actionWidth, 20,
                I18n.format("bwinfohud.gui.aliases.import"));
        btnBack = new GuiButton(BTN_BACK, formLeft, backY, formWidth, 20,
                I18n.format("bwinfohud.gui.aliases.back"));

        buttonList.add(btnType);
        buttonList.add(btnAdd);
        buttonList.add(btnPrev);
        buttonList.add(btnNext);
        buttonList.add(btnCopy);
        buttonList.add(btnImport);
        buttonList.add(btnBack);
        refreshPage();
    }

    private void refreshPage() {
        for (GuiButton button : rowButtons) {
            buttonList.remove(button);
        }
        rowButtons.clear();
        rowEntries.clear();

        List<UpgradeAliases.Entry> all = UpgradeAliases.snapshot();
        pageCount = Math.max(1, (all.size() + visibleRows - 1) / visibleRows);
        if (page < 0) {
            page = 0;
        }
        if (page >= pageCount) {
            page = pageCount - 1;
        }
        int start = page * visibleRows;
        for (int i = 0; i < visibleRows; i++) {
            int index = start + i;
            if (index >= all.size()) {
                break;
            }
            UpgradeAliases.Entry entry = all.get(index);
            rowEntries.add(entry);
            GuiButton delete = new GuiButton(BTN_DELETE_BASE + i,
                    listLeft + formWidth - deleteWidth, listTop + i * 22, deleteWidth, 18,
                    I18n.format("bwinfohud.gui.aliases.delete"));
            rowButtons.add(delete);
            buttonList.add(delete);
        }
        btnType.displayString = I18n.format("bwinfohud.gui.aliases.type", typeLabel(selectedType));
        btnAdd.displayString = I18n.format(editingEntry != null
                ? "bwinfohud.gui.aliases.save" : "bwinfohud.gui.aliases.add");
        btnPrev.enabled = page > 0;
        btnNext.enabled = page < pageCount - 1;
        btnCopy.enabled = !all.isEmpty();
        btnImport.enabled = true;
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (aliasField != null) {
            aliasField.updateCursorCounter();
        }
        if (levelField != null) {
            levelField.updateCursorCounter();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) {
            return;
        }
        if (button.id == BTN_BACK) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id == BTN_TYPE) {
            selectedType = nextType(selectedType);
            refreshPage();
            return;
        }
        if (button.id == BTN_ADD) {
            addAlias();
            return;
        }
        if (button.id == BTN_PREV) {
            if (page > 0) {
                page--;
                refreshPage();
            }
            return;
        }
        if (button.id == BTN_NEXT) {
            if (page < pageCount - 1) {
                page++;
                refreshPage();
            }
            return;
        }
        if (button.id == BTN_COPY) {
            copyAllAliases();
            return;
        }
        if (button.id == BTN_IMPORT) {
            importAliases();
            return;
        }
        if (button.id >= BTN_DELETE_BASE && button.id < BTN_DELETE_BASE + rowEntries.size()) {
            UpgradeAliases.Entry entry = rowEntries.get(button.id - BTN_DELETE_BASE);
            UpgradeAliases.RemoveResult result = UpgradeAliases.remove(entry.type, entry.text);
            if (result == UpgradeAliases.RemoveResult.REMOVED) {
                statusText = I18n.format("bwinfohud.gui.aliases.removed", entry.text);
                if (editingEntry != null && sameEntry(editingEntry, entry)) {
                    editingEntry = null;
                    aliasField.setText("");
                    levelField.setText("");
                }
            } else if (result == UpgradeAliases.RemoveResult.NOT_FOUND) {
                statusText = I18n.format("bwinfohud.gui.aliases.notfound");
            } else {
                statusText = I18n.format("bwinfohud.gui.aliases.savefailed");
            }
            refreshPage();
        }
    }

    private void addAlias() {
        String levelRaw = levelField.getText().trim();
        int level = UpgradeAliases.LEVEL_AUTO;
        if (!levelRaw.isEmpty()) {
            try {
                level = Integer.parseInt(levelRaw);
            } catch (NumberFormatException e) {
                statusText = I18n.format("bwinfohud.gui.aliases.bad.level");
                return;
            }
            if (level < UpgradeAliases.MIN_LEVEL || level > UpgradeAliases.MAX_LEVEL) {
                statusText = I18n.format("bwinfohud.gui.aliases.bad.level");
                return;
            }
        }
        String rawAlias = aliasField.getText();
        String displayAlias = UpgradeAliases.normalizeAliasText(rawAlias);
        UpgradeAliases.AddResult result = editingEntry == null
                ? UpgradeAliases.add(selectedType, rawAlias, level)
                : UpgradeAliases.replace(editingEntry.type, editingEntry.text,
                        selectedType, rawAlias, level);
        switch (result) {
            case ADDED:
                statusText = I18n.format("bwinfohud.gui.aliases.added", displayAlias);
                editingEntry = null;
                aliasField.setText("");
                aliasField.setFocused(true);
                levelField.setFocused(false);
                page = Integer.MAX_VALUE;
                refreshPage();
                return;
            case UPDATED:
                statusText = I18n.format("bwinfohud.gui.aliases.updated", displayAlias);
                editingEntry = null;
                aliasField.setText("");
                aliasField.setFocused(true);
                levelField.setFocused(false);
                refreshPage();
                return;
            case EMPTY:
                statusText = I18n.format("bwinfohud.gui.aliases.empty");
                return;
            case TOO_SHORT:
                statusText = I18n.format("bwinfohud.gui.aliases.short");
                return;
            case TOO_LONG:
                statusText = I18n.format("bwinfohud.gui.aliases.long");
                return;
            case INVALID_CHAR:
                statusText = I18n.format("bwinfohud.gui.aliases.badchar");
                return;
            case LIMIT:
                statusText = I18n.format("bwinfohud.gui.aliases.limit");
                return;
            case INVALID_LEVEL:
                statusText = I18n.format("bwinfohud.gui.aliases.bad.level");
                return;
            case SAVE_FAILED:
            default:
                statusText = I18n.format("bwinfohud.gui.aliases.savefailed");
        }
    }

    private void copyAllAliases() {
        List<UpgradeAliases.Entry> all = UpgradeAliases.snapshot();
        if (all.isEmpty()) {
            statusText = I18n.format("bwinfohud.gui.aliases.copy.none");
            return;
        }
        try {
            GuiScreen.setClipboardString(UpgradeAliases.exportText());
            statusText = I18n.format("bwinfohud.gui.aliases.copy.done", Integer.valueOf(all.size()));
        } catch (RuntimeException e) {
            statusText = I18n.format("bwinfohud.gui.aliases.copy.failed");
        }
    }

    private void importAliases() {
        String clip;
        try {
            clip = GuiScreen.getClipboardString();
        } catch (RuntimeException e) {
            clip = null;
        }
        if (clip == null || clip.trim().isEmpty()) {
            statusText = I18n.format("bwinfohud.gui.aliases.import.empty");
            return;
        }
        UpgradeAliases.ImportResult result = UpgradeAliases.importText(clip);
        if (result.saveFailed) {
            statusText = I18n.format("bwinfohud.gui.aliases.savefailed");
        } else if (result.added == 0 && result.updated == 0) {
            statusText = I18n.format("bwinfohud.gui.aliases.import.none");
        } else if (result.limitReached) {
            statusText = I18n.format("bwinfohud.gui.aliases.import.limit",
                    Integer.valueOf(result.added), Integer.valueOf(result.updated),
                    Integer.valueOf(result.ignored));
        } else if (result.ignored > 0) {
            statusText = I18n.format("bwinfohud.gui.aliases.import.skipped",
                    Integer.valueOf(result.added), Integer.valueOf(result.updated),
                    Integer.valueOf(result.ignored));
        } else {
            statusText = I18n.format("bwinfohud.gui.aliases.import.done",
                    Integer.valueOf(result.added), Integer.valueOf(result.updated));
        }
        refreshPage();
    }

    private boolean loadEntryAt(int mouseX, int mouseY) {
        if (aliasField == null || levelField == null) {
            return false;
        }
        int textRight = listLeft + formWidth - deleteWidth - 2;
        for (int i = 0; i < rowEntries.size(); i++) {
            int rowY = listTop + i * 22;
            if (mouseX >= listLeft + 2 && mouseX < textRight
                    && mouseY >= rowY && mouseY < rowY + 18) {
                UpgradeAliases.Entry entry = rowEntries.get(i);
                editingEntry = entry;
                selectedType = entry.type;
                aliasField.setText(entry.text);
                levelField.setText(entry.level > 0 ? Integer.toString(entry.level) : "");
                aliasField.setFocused(true);
                levelField.setFocused(false);
                aliasField.setCursorPositionEnd();
                statusText = I18n.format("bwinfohud.gui.aliases.loaded");
                refreshPage();
                return true;
            }
        }
        return false;
    }

    private void drawButtonTooltips(int mouseX, int mouseY) {
        String key = null;
        if (isOverButton(btnCopy, mouseX, mouseY)) {
            key = "bwinfohud.gui.aliases.copy.tooltip";
        } else if (isOverButton(btnImport, mouseX, mouseY)) {
            key = "bwinfohud.gui.aliases.import.tooltip";
        }
        if (key == null) {
            return;
        }
        List<String> lines = new ArrayList<String>();
        for (int i = 1; i <= 3; i++) {
            String lineKey = key + "." + i;
            String line = I18n.format(lineKey);
            if (line == null || line.equals(lineKey)) {
                break;
            }
            lines.add(line);
        }
        if (!lines.isEmpty()) {
            drawHoveringText(lines, mouseX, mouseY);
        }
    }

    private static boolean isOverButton(GuiButton button, int mouseX, int mouseY) {
        return button != null && button.visible
                && mouseX >= button.xPosition && mouseY >= button.yPosition
                && mouseX < button.xPosition + button.width
                && mouseY < button.yPosition + button.height;
    }

    private static boolean sameEntry(UpgradeAliases.Entry a, UpgradeAliases.Entry b) {
        return a != null && b != null && a.type == b.type && a.text.equals(b.text);
    }

    private void cancelEditing() {
        editingEntry = null;
        aliasField.setText("");
        levelField.setText("");
        aliasField.setFocused(false);
        levelField.setFocused(false);
        statusText = "";
        refreshPage();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int titleY = height < 260 ? 6 : 10;
        int hintY = height < 260 ? 16 : 22;
        int hint2Y = height < 260 ? 26 : 33;
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.aliases.title"),
                width / 2, titleY, 0xFFFFFF);
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.aliases.hint"),
                width / 2, hintY, 0xA0A0A0);
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.aliases.hint2"),
                width / 2, hint2Y, 0xA0A0A0);
        super.drawScreen(mouseX, mouseY, partialTicks);

        aliasField.drawTextBoxWithPlaceholder();
        levelField.drawTextBoxWithPlaceholder();

        List<UpgradeAliases.Entry> all = UpgradeAliases.snapshot();
        fontRendererObj.drawString(I18n.format("bwinfohud.gui.aliases.list.header",
                Integer.valueOf(all.size())), listLeft + 2, listHeaderY, 0xD0D0D0);
        if (all.isEmpty()) {
            drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.aliases.list.empty"),
                    formLeft + formWidth / 2, listTop + 12, 0x909090);
        } else {
            for (int i = 0; i < rowEntries.size(); i++) {
                UpgradeAliases.Entry entry = rowEntries.get(i);
                int rowY = listTop + i * 22;
                String line = I18n.format("bwinfohud.gui.aliases.entry",
                        typeLabel(entry.type), entry.text, levelLabel(entry.level));
                int maxWidth = listLeft + formWidth - deleteWidth - 8 - (listLeft + 6);
                line = fontRendererObj.trimStringToWidth(line, Math.max(20, maxWidth));
                fontRendererObj.drawStringWithShadow(line, listLeft + 6, rowY + 5, 0xFFFFFF);
            }
        }

        String pageText = I18n.format("bwinfohud.gui.aliases.page",
                Integer.valueOf(page + 1), Integer.valueOf(pageCount));
        drawCenteredString(fontRendererObj, pageText, formLeft + formWidth / 2, pageBarY + 6, 0xCCCCCC);

        boolean hasStatus = !statusText.isEmpty();
        String message = hasStatus ? statusText : I18n.format("bwinfohud.gui.aliases.formhint");
        int messageWidth = fontRendererObj.getStringWidth(UpgradeParser.stripColor(message));
        int maxMessageWidth = Math.max(20, width - 8);
        if (messageWidth > maxMessageWidth) {
            message = fontRendererObj.trimStringToWidth(message, maxMessageWidth - 3) + "...";
            messageWidth = fontRendererObj.getStringWidth(UpgradeParser.stripColor(message));
        }
        int messageX = Math.max(4, width / 2 - messageWidth / 2);
        fontRendererObj.drawStringWithShadow(message, messageX, statusY, hasStatus ? 0xFFFFFF : 0x909090);
        drawButtonTooltips(mouseX, mouseY);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        // Only route clicks inside a field to that field. Buttons keep the
        // current text field focused; clicking blank space clears focus.
        boolean clickedField = false;
        if (aliasField != null && levelField != null
                && mouseX >= aliasX && mouseX < aliasX + fieldWidth
                && mouseY >= aliasY && mouseY < aliasY + 18) {
            levelField.setFocused(false);
            aliasField.mouseClicked(mouseX, mouseY, mouseButton);
            clickedField = true;
        } else if (aliasField != null && levelField != null
                && mouseX >= levelX && mouseX < levelX + levelWidth
                && mouseY >= levelY && mouseY < levelY + 18) {
            aliasField.setFocused(false);
            levelField.mouseClicked(mouseX, mouseY, mouseButton);
            clickedField = true;
        }
        boolean clickedRow = false;
        if (!clickedField && mouseButton == 0 && !isOverButton(mouseX, mouseY)
                && aliasField != null && levelField != null) {
            clickedRow = loadEntryAt(mouseX, mouseY);
        }
        if (!clickedField && !clickedRow && !isOverButton(mouseX, mouseY)
                && aliasField != null && levelField != null) {
            aliasField.setFocused(false);
            levelField.setFocused(false);
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private boolean isOverButton(int mouseX, int mouseY) {
        for (GuiButton button : buttonList) {
            if (button.visible
                    && mouseX >= button.xPosition && mouseY >= button.yPosition
                    && mouseX < button.xPosition + button.width
                    && mouseY < button.yPosition + button.height) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            if (editingEntry != null) {
                cancelEditing();
                return;
            }
            mc.displayGuiScreen(parent);
            return;
        }
        if (keyCode == 28 && !aliasField.getText().trim().isEmpty()) {
            addAlias();
            return;
        }
        if (levelField.isFocused() && keyCode == 0 && !Character.isDigit(typedChar)) {
            return;
        }
        boolean aliasChanged = aliasField.textboxKeyTyped(typedChar, keyCode);
        boolean levelChanged = levelField.textboxKeyTyped(typedChar, keyCode);
        if ((aliasChanged || levelChanged) && !statusText.isEmpty()) {
            statusText = "";
        }
        if (!aliasChanged && !levelChanged) {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
    }

    private static UpgradeParser.Type nextType(UpgradeParser.Type current) {
        UpgradeParser.Type[] values = UpgradeParser.Type.values();
        return values[(current.ordinal() + 1) % values.length];
    }

    private static String typeLabel(UpgradeParser.Type type) {
        switch (type) {
            case PROTECTION:
                return I18n.format("bwinfohud.prot");
            case SHARPNESS:
                return I18n.format("bwinfohud.sharp");
            case MINING:
                return I18n.format("bwinfohud.mining");
            case FORGE:
            default:
                return I18n.format("bwinfohud.forge");
        }
    }

    private static String levelLabel(int level) {
        if (level <= 0) {
            return I18n.format("bwinfohud.gui.aliases.level.auto");
        }
        return I18n.format("bwinfohud.gui.aliases.level.fixed", Integer.valueOf(level));
    }
}