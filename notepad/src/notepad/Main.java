package notepad;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

/**
 * Главный класс программы — точка входа.
 * Отвечает за:
 *   1. Установку системного внешнего вида (LookAndFeel)
 *   2. Создание и отображение главного окна в потоке диспетчера событий (EDT)
 */
public class Main {

    public static void main(String[] args) {
        // Swing НЕ является потокобезопасным, поэтому все операции с UI
        // должны выполняться в специальном потоке — Event Dispatch Thread (EDT).
        // Метод invokeLater ставит задачу в очередь EDT.
        SwingUtilities.invokeLater(() -> {


            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ClassNotFoundException | InstantiationException |
                     IllegalAccessException | UnsupportedLookAndFeelException e) {
                System.err.println("Не удалось установить системную тему: " + e.getMessage());
            }

            // Создаём и показываем главное окно редактора
            EditorFrame editor = new EditorFrame();
            editor.setVisible(true);
        });
    }
}
