package notepad;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Диалоговое окно «Найти и заменить».
 * Является немодальным (немодальным, чтобы пользователь мог видеть текст
 * в основном окне при поиске).
 *
 * Содержит:
 *   - поле ввода искомой строки
 *   - поле ввода строки замены
 *   - чекбокс «Учитывать регистр»
 *   - кнопки: «Найти далее», «Заменить», «Заменить всё», «Закрыть»
 */
public class FindReplaceDialog extends JDialog {

    private final JTextArea textArea;          // ссылка на текстовую область главного окна
    private final JTextField searchField;      // поле ввода искомого текста
    private final JTextField replaceField;     // поле ввода текста замены
    private final JCheckBox caseSensitiveBox;  // чекбокс учёта регистра

    /**
     * Конструктор диалога.
     *
     * @param owner    родительское окно (главный фрейм)
     * @param textArea ссылка на JTextArea, в которой будем искать
     */
    public FindReplaceDialog(Frame owner, JTextArea textArea) {
        super(owner, "Найти и заменить", false); // false = немодальное окно
        this.textArea = textArea;

        // --- Создание компонентов ---
        searchField = new JTextField(20);
        replaceField = new JTextField(20);
        caseSensitiveBox = new JCheckBox("Учитывать регистр");

        JButton btnFindNext = new JButton("Найти далее");
        JButton btnReplace = new JButton("Заменить");
        JButton btnReplaceAll = new JButton("Заменить всё");
        JButton btnClose = new JButton("Закрыть");

        // --- Размещение компонентов с помощью GridBagLayout ---
        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5); // отступы между компонентами
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Строка 0: метка + поле поиска
        gbc.gridx = 0; gbc.gridy = 0;
        add(new JLabel("Найти:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        add(searchField, gbc);

        // Строка 1: метка + поле замены
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1;
        add(new JLabel("Заменить на:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        add(replaceField, gbc);

        // Строка 2: чекбокс
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 3;
        add(caseSensitiveBox, gbc);

        // Строка 3: кнопки
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        add(btnFindNext, gbc);
        gbc.gridx = 1;
        add(btnReplace, gbc);
        gbc.gridx = 2;
        add(btnReplaceAll, gbc);

        // Строка 4: кнопка закрытия
        gbc.gridx = 2; gbc.gridy = 4;
        add(btnClose, gbc);

        // --- Привязка обработчиков событий ---

        // «Найти далее» — ищем следующее вхождение
        btnFindNext.addActionListener(e -> findNext());

        // «Заменить» — заменяем текущее выделение, если оно совпадает с искомым,
        // и переходим к следующему вхождению
        btnReplace.addActionListener(e -> {
            replaceCurrent();
            findNext();
        });

        // «Заменить всё» — заменяем все вхождения разом
        btnReplaceAll.addActionListener(e -> replaceAll());

        // «Закрыть» — скрываем диалог
        btnClose.addActionListener(e -> setVisible(false));

        // Закрытие по крестику в углу
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        // Настройка размера и позиции
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Поиск следующего вхождения искомой строки.
     * Ищет от текущей позиции курсора до конца текста,
     * затем — от начала до позиции курсора (циклический поиск).
     */
    private void findNext() {
        String query = searchField.getText();
        if (query.isEmpty()) return;

        String text = textArea.getText();
        boolean caseSensitive = caseSensitiveBox.isSelected();

        // Если регистр не учитывается, приводим всё к нижнему
        String searchText = caseSensitive ? text : text.toLowerCase();
        String searchQuery = caseSensitive ? query : query.toLowerCase();

        // Начинаем поиск от позиции после текущего курсора
        int startPos = textArea.getCaretPosition();
        int foundIndex = searchText.indexOf(searchQuery, startPos);

        // Если не нашли от курсора до конца — ищем с начала (циклический поиск)
        if (foundIndex == -1) {
            foundIndex = searchText.indexOf(searchQuery, 0);
        }

        if (foundIndex != -1) {
            // Выделяем найденный текст и прокручиваем к нему
            textArea.setCaretPosition(foundIndex);
            textArea.moveCaretPosition(foundIndex + query.length());
            textArea.requestFocusInWindow();
        } else {
            JOptionPane.showMessageDialog(this,
                    "Текст «" + query + "» не найден.",
                    "Поиск", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    /**
     * Заменяет текущее выделение, если оно совпадает с искомым текстом.
     */
    private void replaceCurrent() {
        String query = searchField.getText();
        String replacement = replaceField.getText();
        if (query.isEmpty()) return;

        String selected = textArea.getSelectedText();
        if (selected == null) return;

        boolean caseSensitive = caseSensitiveBox.isSelected();
        boolean matches;
        if (caseSensitive) {
            matches = selected.equals(query);
        } else {
            matches = selected.equalsIgnoreCase(query);
        }

        if (matches) {
            textArea.replaceSelection(replacement);
        }
    }

    /**
     * Заменяет ВСЕ вхождения искомой строки в тексте.
     */
    private void replaceAll() {
        String query = searchField.getText();
        String replacement = replaceField.getText();
        if (query.isEmpty()) return;

        String text = textArea.getText();
        boolean caseSensitive = caseSensitiveBox.isSelected();

        int count = 0;

        if (caseSensitive) {
            // Простая замена с учётом регистра
            String newText = text.replace(query, replacement);
            count = (text.length() - newText.length() +
                    replacement.length() * countOccurrences(text, query)) / Math.max(query.length(), 1);
            // Более надёжный подсчёт:
            count = countOccurrences(text, query);
            textArea.setText(newText);
        } else {
            // Замена без учёта регистра через регулярное выражение
            String regex = "(?i)" + java.util.regex.Pattern.quote(query);
            count = countOccurrences(text.toLowerCase(), query.toLowerCase());
            textArea.setText(text.replaceAll(regex, replacement));
        }

        JOptionPane.showMessageDialog(this,
                "Произведено замен: " + count,
                "Заменить всё", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Вспомогательный метод: подсчитывает количество непересекающихся вхождений
     * подстроки в строку.
     */
    private int countOccurrences(String text, String query) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(query, index)) != -1) {
            count++;
            index += query.length();
        }
        return count;
    }
}
