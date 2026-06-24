package notepad;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Класс FileManager отвечает за операции ввода-вывода:
 * чтение текста из файла и запись текста в файл.
 *
 * Используется современный API java.nio.file (NIO.2),
 * который обеспечивает корректную работу с кодировками
 * и автоматически закрывает потоки.
 */
public class FileManager {

    /**
     * Читает весь текст из файла в указанной кодировке.
     *
     * @param path    путь к файлу
     * @param charset кодировка (например, UTF-8, Windows-1251)
     * @return содержимое файла в виде строки
     * @throws IOException если файл не найден или недоступен для чтения
     */
    public String readFile(Path path, Charset charset) throws IOException {
        // Files.readString — удобная утилита из Java 11+,
        // читает весь файл целиком в одну строку.
        return Files.readString(path, charset);
    }

    /**
     * Записывает текст в файл в указанной кодировке.
     * Если файл не существует — он будет создан.
     * Если существует — перезаписан.
     *
     * @param path    путь к файлу
     * @param content текст для записи
     * @param charset кодировка
     * @throws IOException если произошла ошибка записи
     */
    public void saveFile(Path path, String content, Charset charset) throws IOException {
        // StandardOpenOption.CREATE    — создать файл, если его нет
        // StandardOpenOption.TRUNCATE_EXISTING — очистить, если файл существует
        // StandardOpenOption.WRITE     — открыть для записи
        Files.writeString(path, content, charset,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);
    }
}
