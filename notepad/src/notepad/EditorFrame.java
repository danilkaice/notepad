package notepad;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Главное окно текстового редактора.
 *
 * Содержит:
 *   - строку меню (Файл, Правка, Формат, Поиск, Справка)
 *   - текстовую область для редактирования (JTextArea)
 *   - строку состояния (позиция курсора, кодировка, статус)
 *   - механизм отмены/повтора (UndoManager)
 *   - отслеживание изменений документа
 */
public class EditorFrame extends JFrame {

    // ===== Компоненты интерфейса =====
    private JTextArea textArea;                 // область для ввода текста
    private JLabel statusLabel;                 // строка состояния внизу
    private JLabel encodingLabel;               // метка кодировки в строке состояния

    // ===== Логика =====
    private final UndoManager undoManager;      // менеджер отмены/повтора
    private final FileManager fileManager;      // модуль работы с файлами
    private FindReplaceDialog findReplaceDialog; // диалог поиска (создаётся лениво)

    // ===== Состояние документа =====
    private File currentFile;                   // текущий открытый файл (null если новый)
    private Charset currentCharset;             // текущая кодировка
    private String lastSavedText;               // текст при последнем сохранении (для проверки изменений)
    private boolean isModified;                 // флаг: был ли документ изменён

    // ===== Элементы меню, состояние которых нужно менять динамически =====
    private JMenuItem undoMenuItem;
    private JMenuItem redoMenuItem;

    // ===== Константы =====
    private static final String APP_TITLE = "Блокнот";
    private static final int DEFAULT_WIDTH = 800;
    private static final int DEFAULT_HEIGHT = 600;

    /**
     * Конструктор: создаёт окно, инициализирует все компоненты.
     */
    public EditorFrame() {
        // --- Базовые настройки окна ---
        setTitle(APP_TITLE);
        setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE); // перехватываем закрытие для подтверждения
        setLocationRelativeTo(null); // центрируем окно на экране
        setMinimumSize(new Dimension(400, 300));

        // --- Инициализация объектов логики ---
        undoManager = new UndoManager();
        undoManager.setLimit(200); // максимум 200 действий в истории отмены
        fileManager = new FileManager();
        currentCharset = StandardCharsets.UTF_8;
        lastSavedText = "";
        isModified = false;

        // --- Создание компонентов UI ---
        initTextArea();
        initMenuBar();
        initStatusBar();

        // --- Обработчик закрытия окна ---
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmAndExit();
            }
        });
    }

    // =========================================================================
    // ИНИЦИАЛИЗАЦИЯ КОМПОНЕНТОВ
    // =========================================================================

    /**
     * Создаёт текстовую область и настраивает слушатели.
     */
    private void initTextArea() {
        textArea = new JTextArea();
        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14)); // моноширинный шрифт, 14pt
        textArea.setTabSize(4); // размер табуляции = 4 пробела
        textArea.setLineWrap(true); // перенос строк включён по умолчанию
        textArea.setWrapStyleWord(true); // перенос по словам (не разрывает слова)
        textArea.setMargin(new Insets(5, 5, 5, 5)); // отступы текста от краёв

        // Оборачиваем в JScrollPane для появления полос прокрутки
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        add(scrollPane, BorderLayout.CENTER); // размещаем в центре окна

        // --- Слушатель отмены/повтора ---
        // Каждый раз, когда текст меняется, UndoManager записывает это в историю
        textArea.getDocument().addUndoableEditListener(e -> {
            undoManager.addEdit(e.getEdit());
            updateUndoRedoState();
        });

        // --- Слушатель изменений документа ---
        // Отслеживает любые изменения текста для установки флага isModified
        textArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { markModified(); }

            @Override
            public void removeUpdate(DocumentEvent e) { markModified(); }

            @Override
            public void changedUpdate(DocumentEvent e) { markModified(); }
        });

        // --- Слушатель позиции курсора (для строки состояния) ---
        textArea.addCaretListener(e -> updateStatusBar());
    }

    /**
     * Создаёт строку меню и все пункты меню.
     */
    private void initMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        // ===================== МЕНЮ «ФАЙЛ» =====================
        JMenu fileMenu = new JMenu("Файл");
        fileMenu.setMnemonic(KeyEvent.VK_F); // Alt+F открывает меню

        JMenuItem newItem = new JMenuItem("Новый", KeyEvent.VK_N);
        newItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK));
        newItem.addActionListener(e -> newFile());

        JMenuItem openItem = new JMenuItem("Открыть...", KeyEvent.VK_O);
        openItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK));
        openItem.addActionListener(e -> openFile());

        JMenuItem saveItem = new JMenuItem("Сохранить", KeyEvent.VK_S);
        saveItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK));
        saveItem.addActionListener(e -> saveFile());

        JMenuItem saveAsItem = new JMenuItem("Сохранить как...");
        saveAsItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S,
                InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
        saveAsItem.addActionListener(e -> saveFileAs());

        JMenuItem exitItem = new JMenuItem("Выход");
        exitItem.addActionListener(e -> confirmAndExit());

        fileMenu.add(newItem);
        fileMenu.add(openItem);
        fileMenu.addSeparator(); // визуальная разделительная линия
        fileMenu.add(saveItem);
        fileMenu.add(saveAsItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        // ===================== МЕНЮ «ПРАВКА» =====================
        JMenu editMenu = new JMenu("Правка");
        editMenu.setMnemonic(KeyEvent.VK_E);

        undoMenuItem = new JMenuItem("Отменить");
        undoMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK));
        undoMenuItem.addActionListener(e -> undo());

        redoMenuItem = new JMenuItem("Повторить");
        redoMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK));
        redoMenuItem.addActionListener(e -> redo());

        JMenuItem cutItem = new JMenuItem("Вырезать");
        cutItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK));
        cutItem.addActionListener(e -> textArea.cut());

        JMenuItem copyItem = new JMenuItem("Копировать");
        copyItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK));
        copyItem.addActionListener(e -> textArea.copy());

        JMenuItem pasteItem = new JMenuItem("Вставить");
        pasteItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK));
        pasteItem.addActionListener(e -> textArea.paste());

        JMenuItem selectAllItem = new JMenuItem("Выделить всё");
        selectAllItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK));
        selectAllItem.addActionListener(e -> textArea.selectAll());

        // Инициально кнопки отмены/повтора неактивны (история пуста)
        undoMenuItem.setEnabled(false);
        redoMenuItem.setEnabled(false);

        editMenu.add(undoMenuItem);
        editMenu.add(redoMenuItem);
        editMenu.addSeparator();
        editMenu.add(cutItem);
        editMenu.add(copyItem);
        editMenu.add(pasteItem);
        editMenu.addSeparator();
        editMenu.add(selectAllItem);

        // ===================== МЕНЮ «ФОРМАТ» =====================
        JMenu formatMenu = new JMenu("Формат");

        // Пункт-чекбокс: перенос строк
        JCheckBoxMenuItem wordWrapItem = new JCheckBoxMenuItem("Перенос строк", true);
        wordWrapItem.addActionListener(e -> {
            boolean wrap = wordWrapItem.isSelected();
            textArea.setLineWrap(wrap);
            textArea.setWrapStyleWord(wrap);
        });

        // Выбор шрифта
        JMenuItem fontItem = new JMenuItem("Шрифт...");
        fontItem.addActionListener(e -> chooseFont());

        formatMenu.add(wordWrapItem);
        formatMenu.add(fontItem);

        // ===================== МЕНЮ «ПОИСК» =====================
        JMenu searchMenu = new JMenu("Поиск");

        JMenuItem findItem = new JMenuItem("Найти и заменить...");
        findItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_H, InputEvent.CTRL_DOWN_MASK));
        findItem.addActionListener(e -> showFindReplaceDialog());

        searchMenu.add(findItem);

        // ===================== МЕНЮ «СПРАВКА» =====================
        JMenu helpMenu = new JMenu("Справка");

        JMenuItem aboutItem = new JMenuItem("О программе");
        aboutItem.addActionListener(e -> showAboutDialog());

        // F5 — вставка текущей даты и времени (как в оригинальном Notepad)
        JMenuItem dateTimeItem = new JMenuItem("Дата и время");
        dateTimeItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        dateTimeItem.addActionListener(e -> {
            String now = LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));
            textArea.replaceSelection(now);
        });

        helpMenu.add(dateTimeItem);
        helpMenu.addSeparator();
        helpMenu.add(aboutItem);

        // --- Добавляем все меню в строку ---
        menuBar.add(fileMenu);
        menuBar.add(editMenu);
        menuBar.add(formatMenu);
        menuBar.add(searchMenu);
        menuBar.add(helpMenu);
        setJMenuBar(menuBar);
    }

    /**
     * Создаёт строку состояния в нижней части окна.
     */
    private void initStatusBar() {
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));

        statusLabel = new JLabel("Строка: 1, Столбец: 1");
        encodingLabel = new JLabel(currentCharset.displayName());

        statusPanel.add(statusLabel, BorderLayout.WEST);
        statusPanel.add(encodingLabel, BorderLayout.EAST);

        add(statusPanel, BorderLayout.SOUTH);
    }

    // =========================================================================
    // ДЕЙСТВИЯ: РАБОТА С ФАЙЛАМИ
    // =========================================================================

    /**
     * Создание нового пустого документа.
     * Если текущий документ изменён — запрашиваем подтверждение.
     */
    private void newFile() {
        if (!confirmSave()) return; // пользователь нажал «Отмена»

        textArea.setText("");
        currentFile = null;
        currentCharset = StandardCharsets.UTF_8;
        lastSavedText = "";
        setModified(false);
        undoManager.discardAllEdits(); // очищаем историю отмены
        updateUndoRedoState();
        updateTitle();
        encodingLabel.setText(currentCharset.displayName());
    }

    /**
     * Открытие существующего файла через диалог выбора.
     */
    private void openFile() {
        if (!confirmSave()) return;

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Открыть файл");
        // Показываем только .txt файлы и все файлы
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Текстовые файлы (*.txt)", "txt"));

        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                // Читаем файл (по умолчанию в UTF-8)
                String content = fileManager.readFile(file.toPath(), StandardCharsets.UTF_8);
                textArea.setText(content);
                textArea.setCaretPosition(0); // курсор в начало

                currentFile = file;
                currentCharset = StandardCharsets.UTF_8;
                lastSavedText = content;
                setModified(false);
                undoManager.discardAllEdits();
                updateUndoRedoState();
                updateTitle();
                encodingLabel.setText(currentCharset.displayName());

            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Ошибка при чтении файла:\n" + ex.getMessage(),
                        "Ошибка", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /**
     * Сохранение файла. Если файл ещё не сохранён — вызывается «Сохранить как».
     */
    private void saveFile() {
        if (currentFile == null) {
            saveFileAs();
        } else {
            doSave(currentFile, currentCharset);
        }
    }

    /**
     * «Сохранить как» — диалог выбора имени и места для файла.
     */
    private void saveFileAs() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Сохранить как");

        // Если уже есть текущий файл — открываем диалог в его папке
        if (currentFile != null) {
            chooser.setSelectedFile(currentFile);
        }

        int result = chooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            // Если пользователь не указал расширение — добавляем .txt
            if (!file.getName().contains(".")) {
                file = new File(file.getAbsolutePath() + ".txt");
            }

            // Проверяем, не существует ли файл
            if (file.exists()) {
                int confirm = JOptionPane.showConfirmDialog(this,
                        "Файл «" + file.getName() + "» уже существует.\nПерезаписать?",
                        "Подтверждение", JOptionPane.YES_NO_OPTION);
                if (confirm != JOptionPane.YES_OPTION) return;
            }

            doSave(file, currentCharset);
        }
    }

    /**
     * Непосредственная запись текста в файл.
     */
    private void doSave(File file, Charset charset) {
        try {
            String content = textArea.getText();
            fileManager.saveFile(file.toPath(), content, charset);
            currentFile = file;
            currentCharset = charset;
            lastSavedText = content;
            setModified(false);
            updateTitle();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Ошибка при сохранении файла:\n" + ex.getMessage(),
                    "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =========================================================================
    // ДЕЙСТВИЯ: ПРАВКА (ОТМЕНА / ПОВТОР)
    // =========================================================================

    /**
     * Отмена последнего действия.
     */
    private void undo() {
        try {
            if (undoManager.canUndo()) {
                undoManager.undo();
                updateUndoRedoState();
            }
        } catch (CannotUndoException ex) {
            // Ничего отменять
        }
    }

    /**
     * Повтор отменённого действия.
     */
    private void redo() {
        try {
            if (undoManager.canRedo()) {
                undoManager.redo();
                updateUndoRedoState();
            }
        } catch (CannotRedoException ex) {
            // Ничего повторять
        }
    }

    /**
     * Обновляет доступность пунктов меню «Отменить» / «Повторить».
     */
    private void updateUndoRedoState() {
        if (undoMenuItem != null) {
            undoMenuItem.setEnabled(undoManager.canUndo());
        }
        if (redoMenuItem != null) {
            redoMenuItem.setEnabled(undoManager.canRedo());
        }
    }

    // =========================================================================
    // ДЕЙСТВИЯ: ФОРМАТИРОВАНИЕ
    // =========================================================================

    /**
     * Диалог выбора шрифта.
     * Использует стандартные списки шрифтов системы.
     */
    private void chooseFont() {
        // Получаем доступные в системе шрифты
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        String[] fontNames = ge.getAvailableFontFamilyNames();

        Font currentFont = textArea.getFont();

        // Создаём простой диалог с выпадающими списками
        JComboBox<String> fontFamilyBox = new JComboBox<>(fontNames);
        fontFamilyBox.setSelectedItem(currentFont.getFamily());

        String[] sizes = {"10", "11", "12", "13", "14", "16", "18", "20", "24", "28", "32", "36"};
        JComboBox<String> fontSizeBox = new JComboBox<>(sizes);
        fontSizeBox.setSelectedItem(String.valueOf(currentFont.getSize()));

        String[] styles = {"Обычный", "Полужирный", "Курсив", "Полужирный курсив"};
        JComboBox<String> fontStyleBox = new JComboBox<>(styles);
        int currentStyle = currentFont.getStyle();
        if (currentStyle == Font.BOLD) fontStyleBox.setSelectedItem("Полужирный");
        else if (currentStyle == Font.ITALIC) fontStyleBox.setSelectedItem("Курсив");
        else if (currentStyle == (Font.BOLD | Font.ITALIC)) fontStyleBox.setSelectedItem("Полужирный курсив");

        // Формируем панель диалога
        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));
        panel.add(new JLabel("Шрифт:"));
        panel.add(fontFamilyBox);
        panel.add(new JLabel("Размер:"));
        panel.add(fontSizeBox);
        panel.add(new JLabel("Начертание:"));
        panel.add(fontStyleBox);

        int result = JOptionPane.showConfirmDialog(this, panel,
                "Выбор шрифта", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result == JOptionPane.OK_OPTION) {
            String family = (String) fontFamilyBox.getSelectedItem();
            int size = Integer.parseInt((String) fontSizeBox.getSelectedItem());

            String styleStr = (String) fontStyleBox.getSelectedItem();
            int style = Font.PLAIN;
            if ("Полужирный".equals(styleStr)) style = Font.BOLD;
            else if ("Курсив".equals(styleStr)) style = Font.ITALIC;
            else if ("Полужирный курсив".equals(styleStr)) style = Font.BOLD | Font.ITALIC;

            textArea.setFont(new Font(family, style, size));
        }
    }

    // =========================================================================
    // ДЕЙСТВИЯ: ПОИСК
    // =========================================================================

    /**
     * Показывает (или создаёт) диалог «Найти и заменить».
     */
    private void showFindReplaceDialog() {
        if (findReplaceDialog == null || !findReplaceDialog.isDisplayable()) {
            findReplaceDialog = new FindReplaceDialog(this, textArea);
        }
        findReplaceDialog.setVisible(true);
        findReplaceDialog.toFront(); // выводим поверх других окон
    }

    // =========================================================================
    // ДЕЙСТВИЯ: ИНФОРМАЦИОННЫЕ ДИАЛОГИ
    // =========================================================================

    /**
     * Окно «О программе».
     */
    private void showAboutDialog() {
        JOptionPane.showMessageDialog(this,
                "<html><b>Блокнот</b><br>" +
                        "Версия 1.0<br><br>" +
                        "Текстовый редактор на Java<br>" +
                        "Курсовая работа Зеленовского Д.М.</html>",
                "О программе",
                JOptionPane.INFORMATION_MESSAGE);
    }

    // =========================================================================
    // УПРАВЛЕНИЕ СОСТОЯНИЕМ ДОКУМЕНТА
    // =========================================================================

    /**
     * Помечает документ как изменённый.
     */
    private void markModified() {
        if (!isModified) {
            setModified(true);
        }
    }

    /**
     * Устанавливает флаг изменения и обновляет заголовок окна.
     */
    private void setModified(boolean modified) {
        this.isModified = modified;
        updateTitle();
    }

    /**
     * Обновляет заголовок окна: добавляет «*» если документ изменён,
     * и показывает имя файла.
     */
    private void updateTitle() {
        String fileName = (currentFile != null) ? currentFile.getName() : "Без имени";
        String marker = isModified ? " *" : "";
        setTitle(fileName + marker + " — " + APP_TITLE);
    }

    /**
     * Обновляет строку состояния: текущая строка и столбец.
     */
    private void updateStatusBar() {
        try {
            int caretPos = textArea.getCaretPosition();
            int line = textArea.getLineOfOffset(caretPos) + 1;
            int column = caretPos - textArea.getLineStartOffset(line - 1) + 1;
            statusLabel.setText("Строка: " + line + ", Столбец: " + column);
        } catch (Exception ex) {
            statusLabel.setText("Строка: 1, Столбец: 1");
        }
    }

    // =========================================================================
    // ПОДТВЕРЖДЕНИЕ СОХРАНЕНИЯ ПРИ ЗАКРЫТИИ / СОЗДАНИИ НОВОГО
    // =========================================================================

    /**
     * Если документ изменён, спрашивает пользователя, нужно ли сохранить.
     *
     * @return true — можно продолжать (сохранили или отказались),
     *         false — пользователь нажал «Отмена»
     */
    private boolean confirmSave() {
        if (!isModified) return true;

        int result = JOptionPane.showConfirmDialog(this,
                "Документ был изменён. Сохранить изменения?",
                "Подтверждение",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);

        switch (result) {
            case JOptionPane.YES_OPTION:
                saveFile();
                return !isModified; // если сохранение прошло успешно
            case JOptionPane.NO_OPTION:
                return true;
            default: // CANCEL или закрытие диалога
                return false;
        }
    }

    /**
     * Закрытие приложения с подтверждением.
     */
    private void confirmAndExit() {
        if (confirmSave()) {
            dispose(); // закрываем окно
            System.exit(0); // завершаем процесс JVM
        }
    }
}
