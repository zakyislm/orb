package com.orb.core.utils;

import javax.swing.JDialog;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Anggota 1 & 2: utilitas overlay layar penuh untuk memilih area persegi panjang maupun
 * jalur bebas (freehand lasso) dengan mouse.
 */
public final class ScreenSelectionOverlay {
    private ScreenSelectionOverlay() {
    }

    public static Optional<Rectangle> selectArea() {
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        AtomicReference<Rectangle> selectedArea = new AtomicReference<>();

        JDialog overlay = new JDialog((java.awt.Frame) null, true);
        overlay.setUndecorated(true);
        overlay.setAlwaysOnTop(true);
        overlay.setBounds(0, 0, screenSize.width, screenSize.height);
        overlay.setBackground(new Color(0, 0, 0, 90));
        overlay.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

        AtomicReference<Point> startPoint = new AtomicReference<>();
        AtomicReference<Point> currentPoint = new AtomicReference<>();

        JPanel canvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Point start = startPoint.get();
                Point end = currentPoint.get();
                if (start != null && end != null) {
                    Rectangle rect = buildRect(start, end);
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setColor(new Color(255, 255, 255, 45));
                    g2.fillRect(rect.x, rect.y, rect.width, rect.height);
                    g2.setColor(new Color(88, 166, 255));
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRect(rect.x, rect.y, rect.width, rect.height);
                    g2.dispose();
                }
            }
        };
        canvas.setOpaque(false);

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                startPoint.set(e.getPoint());
                currentPoint.set(e.getPoint());
                canvas.repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                currentPoint.set(e.getPoint());
                canvas.repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                Point start = startPoint.get();
                if (start != null) {
                    Rectangle rect = buildRect(start, e.getPoint());
                    if (rect.width >= 5 && rect.height >= 5) {
                        selectedArea.set(rect);
                    }
                }
                overlay.dispose();
            }
        };

        canvas.addMouseListener(mouseHandler);
        canvas.addMouseMotionListener(mouseHandler);
        overlay.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    selectedArea.set(null);
                    overlay.dispose();
                }
            }
        });

        overlay.setContentPane(canvas);
        overlay.setVisible(true);

        return Optional.ofNullable(selectedArea.get());
    }

    public static Optional<Polygon> selectFreehandPath() {
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        AtomicReference<Polygon> selectedPolygon = new AtomicReference<>();
        List<Point> points = new ArrayList<>();

        JDialog overlay = new JDialog((java.awt.Frame) null, true);
        overlay.setUndecorated(true);
        overlay.setAlwaysOnTop(true);
        overlay.setBounds(0, 0, screenSize.width, screenSize.height);
        overlay.setBackground(new Color(0, 0, 0, 90));
        overlay.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

        JPanel canvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (points.size() > 1) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                    Path2D path = new Path2D.Float();
                    Point first = points.get(0);
                    path.moveTo(first.x, first.y);
                    for (int i = 1; i < points.size(); i++) {
                        Point pt = points.get(i);
                        path.lineTo(pt.x, pt.y);
                    }
                    path.closePath();

                    g2.setColor(new Color(255, 255, 255, 45));
                    g2.fill(path);
                    g2.setColor(new Color(88, 166, 255));
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(path);
                    g2.dispose();
                }
            }
        };
        canvas.setOpaque(false);

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                points.clear();
                points.add(e.getPoint());
                canvas.repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                points.add(e.getPoint());
                canvas.repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                points.add(e.getPoint());
                if (points.size() >= 3) {
                    Polygon polygon = new Polygon();
                    for (Point pt : points) {
                        polygon.addPoint(pt.x, pt.y);
                    }
                    Rectangle bounds = polygon.getBounds();
                    if (bounds.width >= 5 && bounds.height >= 5) {
                        selectedPolygon.set(polygon);
                    }
                }
                overlay.dispose();
            }
        };

        canvas.addMouseListener(mouseHandler);
        canvas.addMouseMotionListener(mouseHandler);
        overlay.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    selectedPolygon.set(null);
                    overlay.dispose();
                }
            }
        });

        overlay.setContentPane(canvas);
        overlay.setVisible(true);

        return Optional.ofNullable(selectedPolygon.get());
    }

    private static Rectangle buildRect(Point a, Point b) {
        int x = Math.min(a.x, b.x);
        int y = Math.min(a.y, b.y);
        int width = Math.abs(a.x - b.x);
        int height = Math.abs(a.y - b.y);
        return new Rectangle(x, y, width, height);
    }
}