package inc_uat.kg.svettofor;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.Timer;
import com.fasterxml.jackson.databind.ObjectMapper;

public class Svetofor {

    private static JFrame frame;
    private static TrafficLightPanel lightPanel;
    private static boolean isAdmin = false;

    private static Map<String, Timer> blinkTimers = new HashMap<>();
    private static Map<String, Boolean> showLights = new HashMap<>();

    private static final String SERVER_URL = "http://localhost:8080/api/incident";
    private static final ObjectMapper mapper = new ObjectMapper();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Svetofor::showRoleSelection);
    }

    private static void showRoleSelection() {
        String[] options = {"Админ", "Специалист"};
        int choice = JOptionPane.showOptionDialog(null, "Выберите роль:",
                "Выбор роли", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, options, options[0]);

        if (choice == 0) showLogin();
        else if (choice == 1) { isAdmin = false; showTrafficLight(); }
        else System.exit(0);
    }

    private static void showLogin() {
        JTextField loginField = new JTextField();
        JPasswordField passwordField = new JPasswordField();
        Object[] fields = {"Логин:", loginField, "Пароль:", passwordField};

        int option = JOptionPane.showConfirmDialog(null, fields, "Вход для админа",
                JOptionPane.OK_CANCEL_OPTION);

        if (option == JOptionPane.OK_OPTION) {
            String login = loginField.getText();
            String password = new String(passwordField.getPassword());
            if (login.equals("s_mirlanova") && password.equals("inc&uat")) {
                isAdmin = true;
                showTrafficLight();
            } else {
                JOptionPane.showMessageDialog(null, "Неверный логин или пароль", "Ошибка", JOptionPane.ERROR_MESSAGE);
                showRoleSelection();
            }
        } else showRoleSelection();
    }

    private static void showTrafficLight() {
        frame = new JFrame("Светофор");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(140, 255);
        frame.setResizable(false);
        frame.setAlwaysOnTop(true);

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        int x = screenSize.width - frame.getWidth() - 70;
        int y = screenSize.height - frame.getHeight() - 70;
        frame.setLocation(x, y);

        lightPanel = new TrafficLightPanel();
        frame.add(lightPanel);

        showLights.put("red", true);
        showLights.put("yellow", true);
        showLights.put("green", true);

        frame.setVisible(true);

        // Таймер синхронизации с сервером каждые 2 сек
        new Timer().scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                Map<String, Boolean> lightsFromServer = IncidentChecker.getLightsFromServer();
                if (lightsFromServer != null) {
                    for (String color : lightsFromServer.keySet()) {
                        if (lightsFromServer.get(color)) startBlinking(color);
                        else stopBlinking(color);
                    }
                }
            }
        }, 0, 2000);
    }

    // Запуск мигания цвета (15 секунд)
    private static void startBlinking(String color) {
        stopBlinking(color); // остановим, если уже мигает

        Timer timer = new Timer();
        showLights.put(color, true);

        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                boolean current = showLights.getOrDefault(color, true);
                showLights.put(color, !current);
                if (lightPanel != null) lightPanel.repaint();
            }
        }, 0, 300);

        blinkTimers.put(color, timer);

        // Авто-выключение через 15 секунд
        new Timer().schedule(new TimerTask() {
            @Override
            public void run() {
                stopBlinking(color);
            }
        }, 15000);
    }

    // Остановка мигания
    private static void stopBlinking(String color) {
        Timer timer = blinkTimers.get(color);
        if (timer != null) {
            timer.cancel();
            blinkTimers.remove(color);
        }
        showLights.put(color, true);
        if (lightPanel != null) lightPanel.repaint();
    }

    // TrafficLightPanel — интерфейс остаётся прежним
    static class TrafficLightPanel extends JPanel {
        private final Rectangle redCircle = new Rectangle(33, 20, 50, 50);
        private final Rectangle yellowCircle = new Rectangle(33, 90, 50, 50);
        private final Rectangle greenCircle = new Rectangle(33, 160, 50, 50);

        public TrafficLightPanel() {
            setBackground(Color.DARK_GRAY);
            setPreferredSize(new Dimension(90, 210));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!isAdmin) return;
                    Point p = e.getPoint();
                    try {
                        if (redCircle.contains(p)) IncidentChecker.toggleLightOnServer("red");
                        else if (yellowCircle.contains(p)) IncidentChecker.toggleLightOnServer("yellow");
                        else if (greenCircle.contains(p)) IncidentChecker.toggleLightOnServer("green");
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setFont(new Font("Arial", Font.BOLD, 14));
            g2.setColor(Color.WHITE);

            g2.drawString("Инцидент", redCircle.x - 5, redCircle.y - 5);
            g2.drawString("Алерт", yellowCircle.x + 5, yellowCircle.y - 5);
            g2.drawString("Инцидент решен", greenCircle.x - 30, greenCircle.y - 5);

            drawCircle(g2, redCircle, Color.RED, showLights.getOrDefault("red", true));
            drawCircle(g2, yellowCircle, Color.YELLOW, showLights.getOrDefault("yellow", true));
            drawCircle(g2, greenCircle, Color.GREEN, showLights.getOrDefault("green", true));
        }

        private void drawCircle(Graphics2D g2, Rectangle rect, Color color, boolean visible) {
            Color fill = visible ? color : color.darker().darker();
            GradientPaint gradient = new GradientPaint(
                    rect.x, rect.y, fill.brighter(),
                    rect.x + rect.width, rect.y + rect.height, fill.darker()
            );
            g2.setPaint(gradient);
            g2.fillOval(rect.x, rect.y, rect.width, rect.height);

            if (visible) {
                g2.setColor(new Color(255, 255, 255, 60));
                g2.setStroke(new BasicStroke(2));
                g2.drawOval(rect.x - 2, rect.y - 2, rect.width + 4, rect.height + 4);
            }
            g2.setColor(Color.BLACK);
            g2.drawOval(rect.x, rect.y, rect.width, rect.height);
        }
    }

    // Работа с сервером
    static class IncidentChecker {

        public static Map<String, Boolean> getLightsFromServer() {
            try {
                URL url = new URL(SERVER_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");

                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) sb.append(line);
                in.close();
                return mapper.readValue(sb.toString(), Map.class);
            } catch (Exception e) {
                e.printStackTrace();
                return null;
            }
        }

        public static void toggleLightOnServer(String color) {
            Map<String, Boolean> current = getLightsFromServer();
            boolean status = current != null && current.getOrDefault(color, false);
            try {
                URL url = new URL(SERVER_URL + "?color=" + color + "&status=" + (!status));
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}

