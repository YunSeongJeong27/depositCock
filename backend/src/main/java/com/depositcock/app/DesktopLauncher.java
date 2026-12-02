package com.depositcock.app;

import java.awt.Color;
import java.awt.Desktop;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.JOptionPane;

import com.depositcock.common.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 설치 앱으로 켰을 때 (app.desktop=true): 서버가 뜨면 브라우저로 입금콕 화면을 열고, 메뉴 막대(맥)·알림 영역(Windows)에
 * [입금콕 열기]·[입금콕 끄기] 아이콘을 둔다 (13-5-9). 개발 실행·테스트에서는 아무것도 하지 않는다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DesktopLauncher {

    private final AppProperties properties;
    private final ConfigurableApplicationContext context;

    public static String url(int port) {
        return "http://localhost:" + port + "/";
    }

    /**
     * 서버를 켜기 전에 확인한다. 같은 포트에 입금콕이 이미 떠 있으면 브라우저만 열고 false.
     * 다른 프로그램이 포트를 쓰고 있으면 안내 창을 띄우고 false. 켜도 되면 true
     */
    public static boolean prepare(int port) {
        if (isDepositcockRunning(port)) {
            openBrowser(url(port));
            return false;
        }
        if (!isPortFree(port)) {
            showError("입금콕을 켜지 못했습니다. 이 PC 의 " + port + "번 포트를 다른 프로그램이 쓰고 있습니다.\n"
                    + "다른 프로그램을 끄거나 PC 를 다시 켠 뒤 입금콕을 다시 열어 주세요.");
            return false;
        }
        return true;
    }

    static boolean isDepositcockRunning(int port) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/app/ping"))
                    .timeout(Duration.ofSeconds(2)).GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200 && response.body().contains("depositcock");
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    static boolean isPortFree(int port) {
        try (ServerSocket socket = new ServerSocket(port, 1, InetAddress.getByName("127.0.0.1"))) {
            socket.setReuseAddress(true);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!properties.desktop()) {
            return;
        }
        String url = url(properties.port());
        log.info("입금콕이 켜졌습니다: {}", url);
        installTray(url);
        openBrowser(url);
    }

    /** 입금콕 끄기: 서버를 닫고 프로그램을 끝낸다 (화면의 [입금콕 끄기], 아이콘 메뉴) */
    public void shutdown() {
        Thread thread = new Thread(() -> {
            try {
                Thread.sleep(300); // 화면에 응답이 먼저 가도록
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            int code = SpringApplication.exit(context, () -> 0);
            System.exit(code);
        }, "depositcock-shutdown");
        thread.setDaemon(false);
        thread.start();
    }

    /** 메뉴 막대 아이콘. 못 만들면(화면 없는 환경 등) 아이콘 없이 계속 돈다: 화면의 [입금콕 끄기]로 끈다 */
    private void installTray(String url) {
        try {
            if (GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) {
                log.info("메뉴 막대 아이콘을 쓸 수 없는 환경입니다. 화면의 [입금콕 끄기]로 끌 수 있습니다.");
                return;
            }
            PopupMenu menu = new PopupMenu();
            MenuItem open = new MenuItem("입금콕 열기");
            open.addActionListener(e -> openBrowser(url));
            MenuItem quit = new MenuItem("입금콕 끄기");
            quit.addActionListener(e -> shutdown());
            menu.add(open);
            menu.addSeparator();
            menu.add(quit);
            TrayIcon icon = new TrayIcon(trayImage(), "입금콕", menu);
            icon.setImageAutoSize(true);
            icon.addActionListener(e -> openBrowser(url));
            SystemTray.getSystemTray().add(icon);
        } catch (Exception | Error e) {
            // AWTError(화면 서버에 연결 못 함)는 Exception 이 아니라 Error 라 같이 받는다
            log.warn("메뉴 막대 아이콘을 만들지 못했습니다: {}", e.getMessage());
        }
    }

    private static Image trayImage() {
        try (InputStream in = DesktopLauncher.class.getResourceAsStream("/static/favicon-32.png")) {
            if (in != null) {
                Image image = ImageIO.read(in);
                if (image != null) {
                    return image;
                }
            }
        } catch (IOException ignored) {
            // 아래 그림으로
        }
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x2F, 0x6F, 0xED));
        g.fillOval(1, 1, 30, 30);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        g.drawString("콕", 7, 23);
        g.dispose();
        return image;
    }

    public static void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (Exception | Error e) {
            // 아래 명령으로
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] command = os.contains("mac") ? new String[] {"open", url}
                : os.contains("win") ? new String[] {"rundll32", "url.dll,FileProtocolHandler", url}
                : new String[] {"xdg-open", url};
        try {
            new ProcessBuilder(command).start();
        } catch (IOException e) {
            log.warn("브라우저를 열지 못했습니다. 브라우저 주소창에 {} 를 입력해 주세요.", url);
        }
    }

    private static void showError(String message) {
        System.err.println(message);
        try {
            if (!GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(null, message, "입금콕", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception | Error e) {
            // 창을 못 띄우면 위 출력으로 끝
        }
    }
}
