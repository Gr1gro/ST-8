package com.mycompany.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.net.URL;
import java.net.URLConnection;

import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class App {
    private static final String HTTP_URL = "http://www.papercdcase.com";
    private static final String HTTPS_URL = "https://www.papercdcase.com";
    private static final Path DATA_FILE = Paths.get("data", "data.txt");
    private static final Path RESULT_DIR = Paths.get("result");
    private static final Path RESULT_PDF = RESULT_DIR.resolve("cd.pdf");

    public static void main(String[] args) {
        System.setProperty("webdriver.chrome.driver",
            "C:\\WebDrivers\\chromedriver.exe");

        WebDriver webDriver = null;
        try {
            CdData data = readData(DATA_FILE);
            Files.createDirectories(RESULT_DIR);
            webDriver = new ChromeDriver(createChromeOptions());

            openPaperCdCase(webDriver);
            fillForm(webDriver, data);
            selectPaperAndType(webDriver);
            Files.deleteIfExists(RESULT_PDF);
            submitForm(webDriver);
            saveGeneratedPdf(webDriver);

            System.out.println("Saved CD cover PDF to "
                + RESULT_PDF.toAbsolutePath());
        } catch (Exception e) {
            System.out.println("Error");
            System.out.println(e.toString());
        } finally {
            if (webDriver != null) {
                webDriver.quit();
            }
        }
    }

    static CdData readData(Path dataFile) throws IOException {
        List<String> lines = Files.readAllLines(dataFile, StandardCharsets.UTF_8);
        String artist = "";
        String title = "";
        List<String> tracks = new ArrayList<String>();
        boolean readingTracks = false;

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.length() == 0) {
                continue;
            }
            if (trimmed.startsWith("Artist:")) {
                artist = trimmed.substring("Artist:".length()).trim();
                readingTracks = false;
            } else if (trimmed.startsWith("Title:")) {
                title = trimmed.substring("Title:".length()).trim();
                readingTracks = false;
            } else if (trimmed.equals("Tracks:")) {
                readingTracks = true;
            } else if (readingTracks && tracks.size() < 18) {
                tracks.add(trimmed.replaceFirst("^\\d+\\.\\s*", ""));
            }
        }

        return new CdData(artist, title, tracks);
    }

    static ChromeOptions createChromeOptions() {
        Path absoluteResultDir = RESULT_DIR.toAbsolutePath();
        Map<String, Object> prefs = new HashMap<String, Object>();
        prefs.put("download.default_directory", absoluteResultDir.toString());
        prefs.put("download.prompt_for_download", false);
        prefs.put("download.directory_upgrade", true);
        prefs.put("profile.default_content_setting_values.automatic_downloads", 1);
        prefs.put("plugins.always_open_pdf_externally", true);
        prefs.put("safebrowsing.enabled", true);

        ChromeOptions options = new ChromeOptions();
        options.setAcceptInsecureCerts(true);
        options.setExperimentalOption("prefs", prefs);
        return options;
    }

    static void openPaperCdCase(WebDriver webDriver) {
        try {
            webDriver.get(HTTP_URL);
            return;
        } catch (Exception ignored) {
            webDriver.get(HTTPS_URL);
        }
    }

    static void fillForm(WebDriver webDriver, CdData data) {
        type(first(webDriver,
            By.name("artist"),
            By.id("artist"),
            By.cssSelector("input[name*='artist' i]"),
            By.xpath("//td[contains(., 'Artist')]/following::input[1]"),
            By.xpath("//input[1]")), data.getArtist());

        type(first(webDriver,
            By.name("title"),
            By.id("title"),
            By.cssSelector("input[name*='title' i]"),
            By.xpath("//td[contains(., 'Title')]/following::input[1]"),
            By.xpath("//input[2]")), data.getTitle());

        for (int i = 0; i < data.getTracks().size(); i++) {
            type(first(webDriver, trackLocators(i + 1)), data.getTracks().get(i));
        }
    }

    static void selectPaperAndType(WebDriver webDriver) {
        selectOption(webDriver, first(webDriver,
            By.cssSelector("input[value='jewel']"),
            By.cssSelector("input[value='Jewel']"),
            By.xpath("//input[contains(translate(@value,"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),"
                + "'jewel')]"),
            By.xpath("//label[contains(., 'Jewel')]/input"),
            By.xpath("//input[contains(following-sibling::text(), 'Jewel')]")));

        selectOption(webDriver, first(webDriver,
            By.cssSelector("input[value='a4']"),
            By.cssSelector("input[value='A4']"),
            By.xpath("//input[contains(translate(@value,"
                + "'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),"
                + "'A4')]"),
            By.xpath("//label[contains(., 'A4')]/input")));

        try {
            selectOption(webDriver, first(webDriver,
                By.cssSelector("input[name*='save' i]"),
                By.cssSelector("input[name*='force' i]"),
                By.xpath("//input[contains(., 'Force')]"),
                By.xpath("//input[contains(translate(@name,"
                    + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),"
                    + "'force')]"),
                By.xpath("//input[contains(@name, 'save')]")));
        } catch (NoSuchElementException ignored) {
            // The force-save option is helpful but not mandatory on all versions.
        }
    }

    static void submitForm(WebDriver webDriver) {
        WebElement button = first(webDriver,
            By.cssSelector("input[type='submit']"),
            By.cssSelector("button[type='submit']"),
            By.xpath("//input[contains(translate(@value,"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),"
                + "'create')]"),
            By.xpath("//input[contains(translate(@value,"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),"
                + "'generate')]"),
            By.xpath("//button[contains(translate(.,"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),"
                + "'create')]"));
        click(webDriver, button);
    }

    static void saveGeneratedPdf(WebDriver webDriver)
            throws IOException, InterruptedException {
        Path downloaded = waitForPdfDownload(RESULT_DIR, Duration.ofSeconds(30));
        if (downloaded != null && !downloaded.equals(RESULT_PDF)) {
            Files.move(downloaded, RESULT_PDF, StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        if (downloaded != null) {
            return;
        }

        if (downloadGeneratedPdf(webDriver)) {
            return;
        }

        throw new IOException("PDF was not downloaded or found at generated URL");
    }

    private static By[] trackLocators(int number) {
        return new By[] {
            By.name("track" + number),
            By.name("track_" + number),
            By.name("tracks" + number),
            By.id("track" + number),
            By.xpath("//input[@name='track[]'][" + number + "]"),
            By.xpath("//td[contains(., '" + number + "')]/following::input[1]"),
            By.xpath("//input[" + (number + 2) + "]")
        };
    }

    private static WebElement first(WebDriver webDriver, By... locators) {
        WebDriverWait wait = new WebDriverWait(webDriver, Duration.ofSeconds(10));
        for (By locator : locators) {
            try {
                return wait.until(ExpectedConditions.presenceOfElementLocated(locator));
            } catch (Exception ignored) {
                // Try the next selector because the old site has changed over time.
            }
        }
        throw new NoSuchElementException("None of the fallback selectors matched");
    }

    private static void type(WebElement element, String value) {
        element.clear();
        element.sendKeys(value);
    }

    private static void click(WebDriver webDriver, WebElement element) {
        try {
            element.click();
        } catch (ElementClickInterceptedException e) {
            ((JavascriptExecutor) webDriver).executeScript(
                "arguments[0].click();", element);
        }
    }

    private static void selectOption(WebDriver webDriver, WebElement element) {
        if (!element.isSelected()) {
            click(webDriver, element);
        }
    }

    private static Path waitForPdfDownload(Path dir, Duration timeout)
            throws IOException, InterruptedException {
        long stopAt = System.currentTimeMillis() + timeout.toMillis();
        while (System.currentTimeMillis() < stopAt) {
            Path pdf = findDownloadedPdf(dir);
            if (pdf != null) {
                return pdf;
            }
            Thread.sleep(500);
        }
        return null;
    }

    private static Path findDownloadedPdf(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return null;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir,
                "*.pdf")) {
            for (Path candidate : stream) {
                if (!candidate.getFileName().toString().endsWith(".crdownload")) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static boolean downloadGeneratedPdf(WebDriver webDriver)
            throws IOException {
        List<String> urls = new ArrayList<String>();
        urls.add(webDriver.getCurrentUrl());

        for (WebElement link : webDriver.findElements(By.tagName("a"))) {
            String href = link.getAttribute("href");
            if (href != null && href.length() > 0) {
                urls.add(href);
            }
        }

        for (String candidate : urls) {
            if (candidate == null || candidate.startsWith("data:")) {
                continue;
            }
            if (tryDownloadPdf(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean tryDownloadPdf(String urlText) throws IOException {
        URLConnection connection = new URL(urlText).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        String contentType = connection.getContentType();
        String lowerUrl = urlText.toLowerCase();
        boolean looksLikePdf = lowerUrl.contains(".pdf")
            || lowerUrl.contains("pdf")
            || (contentType != null
            && contentType.toLowerCase().contains("pdf"));

        if (!looksLikePdf) {
            return false;
        }

        Files.copy(connection.getInputStream(), RESULT_PDF,
            StandardCopyOption.REPLACE_EXISTING);
        return Files.exists(RESULT_PDF) && Files.size(RESULT_PDF) > 0;
    }

    static final class CdData {
        private final String artist;
        private final String title;
        private final List<String> tracks;

        CdData(String artist, String title, List<String> tracks) {
            this.artist = artist;
            this.title = title;
            this.tracks = new ArrayList<String>(tracks);
        }

        String getArtist() {
            return artist;
        }

        String getTitle() {
            return title;
        }

        List<String> getTracks() {
            return new ArrayList<String>(tracks);
        }
    }
}
