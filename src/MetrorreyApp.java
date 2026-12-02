import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.*;

public class MetrorreyApp extends JFrame {

    private final Map<String, Estacion> estaciones = new LinkedHashMap<>();
    private final ArrayList<Conexion> conexiones = new ArrayList<>();
    private ArrayList<PasoRuta> rutaActual = new ArrayList<>();

    private JTextField txtOrigen, txtDestino, txtHora;
    private JCheckBox chkMovilidadReducida;
    private JLabel lblError, lblResultado;
    private MapaPanel panelMapa;
    private boolean turnoOrigen = true;

    private String climaActual;
    private int retrasoClima;

    private static final Color AZUL_MARINO = new Color(11, 57, 105);
    private static final Color FONDO_MAPA = new Color(236, 233, 226);

    public MetrorreyApp() {
        setTitle("Metrorrey | Planificador de rutas");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1360, 860);
        setLocationRelativeTo(null);
        iniciarClimaAleatorio();
        redMetro();
        interfaz();
    }

    private void iniciarClimaAleatorio() {
        double azar = Math.random()*100;

        if (azar < 82.7) {
            climaActual = "Favorable";
            retrasoClima = 0;
        } else if (azar < 95) {
            climaActual = "Lluvia";
            retrasoClima = 5;
        } else {
            climaActual = "Tormenta";
            retrasoClima = 10;
        }
    }

    static class Estacion {
        String nombre;
        int x;
        int y;
        HashSet<Integer> lineas = new HashSet<>();

        Estacion(String nombreEstacion, int coordX, int coordY, int... numerosLinea) {
            this.nombre = nombreEstacion;
            this.x = coordX;
            this.y = coordY;
            for (int i = 0; i < numerosLinea.length; i++) {
                this.lineas.add(numerosLinea[i]);
            }
        }

        double distanciaA(Estacion destinoEstacion) {
            double diferenciaX = this.x - destinoEstacion.x;
            double diferenciaY = this.y - destinoEstacion.y;
            return Math.sqrt((diferenciaX * diferenciaX) + (diferenciaY * diferenciaY));
        }
    }

    static class Conexion {
        Estacion origen;
        Estacion destino;
        int linea;
        double distancia;

        Conexion(Estacion estacionOrigen, Estacion estacionDestino, int numeroLinea) {
            this.origen = estacionOrigen;
            this.destino = estacionDestino;
            this.linea = numeroLinea;
            this.distancia = estacionOrigen.distanciaA(estacionDestino);
        }
    }

    static class PasoRuta {
        Estacion estacion;
        int lineaLlegada;
        double g;

        PasoRuta(Estacion estacionActual, int lineaDeLlegada, double costeAcumulado) {
            this.estacion = estacionActual;
            this.lineaLlegada = lineaDeLlegada;
            this.g = costeAcumulado;
        }
    }

    static class NodoAEstrella implements Comparable<NodoAEstrella> {
        Estacion estacion;
        int lineaActual;
        double g;
        double h;
        NodoAEstrella padre;

        NodoAEstrella(Estacion est, int lin, double costeG, double heuristicaH, NodoAEstrella nodoPadre) {
            this.estacion = est;
            this.lineaActual = lin;
            this.g = costeG;
            this.h = heuristicaH;
            this.padre = nodoPadre;
        }

        @Override
        public int compareTo(NodoAEstrella otroNodo) {
            double fPropio = this.g + this.h;
            double fOtro = otroNodo.g + otroNodo.h;
            return Double.compare(fPropio, fOtro);
        }
    }

    private ArrayList<PasoRuta> calcularRuta(Estacion inicio, Estacion meta, boolean horaPunta, boolean movilidadReducida) {
        PriorityQueue<NodoAEstrella> colaAbiertos = new PriorityQueue<>();
        HashMap<String, Double> mapaMejoresCostes = new HashMap<>();
        double penalizacionTransbordo = 90.0;
        double factorMultiplicadorTramo = 1.0;
        if (horaPunta) {
            penalizacionTransbordo = 140.0;
            factorMultiplicadorTramo = 1.20;
        }
        if (movilidadReducida) {
            penalizacionTransbordo = penalizacionTransbordo + 180.0;
        }
        double heuristicaInicial = inicio.distanciaA(meta);
        colaAbiertos.add(new NodoAEstrella(inicio, -1, 0.0, heuristicaInicial, null));
        mapaMejoresCostes.put(inicio.nombre + "_-1", 0.0);
        while (!colaAbiertos.isEmpty()) {
            NodoAEstrella nodoActual = colaAbiertos.poll();
            if (nodoActual.estacion.equals(meta)) {
                ArrayList<PasoRuta> listaCamino = new ArrayList<>();
                NodoAEstrella cursor = nodoActual;
                while (cursor != null) {
                    listaCamino.add(0, new PasoRuta(cursor.estacion, cursor.lineaActual, cursor.g));
                    cursor = cursor.padre;
                }
                return listaCamino;
            }
            String identificadorActual = nodoActual.estacion.nombre + "_" + nodoActual.lineaActual;
            if (mapaMejoresCostes.containsKey(identificadorActual) && mapaMejoresCostes.get(identificadorActual) < nodoActual.g) {
                continue;
            }
            for (int i = 0; i < conexiones.size(); i++) {
                Conexion tramo = conexiones.get(i);
                if (!tramo.origen.equals(nodoActual.estacion)) {
                    continue;
                }
                double costePorTransbordo = 0.0;
                if (nodoActual.lineaActual != -1 && nodoActual.lineaActual != tramo.linea) {
                    costePorTransbordo = penalizacionTransbordo;
                }
                double nuevoCosteG = nodoActual.g + (tramo.distancia * factorMultiplicadorTramo) + costePorTransbordo;
                String identificadorVecino = tramo.destino.nombre + "_" + tramo.linea;

                if (!mapaMejoresCostes.containsKey(identificadorVecino) || nuevoCosteG < mapaMejoresCostes.get(identificadorVecino)) {
                    mapaMejoresCostes.put(identificadorVecino, nuevoCosteG);
                    double heuristicaVecino = tramo.destino.distanciaA(meta);
                    colaAbiertos.add(new NodoAEstrella(tramo.destino, tramo.linea, nuevoCosteG, heuristicaVecino, nodoActual));
                }
            }
        }
        return new ArrayList<>();
    }

    private void redMetro() {
        agregarEstacion("Talleres", 140, 220, 1);
        agregarEstacion("San Bernabé", 175, 255, 1);
        agregarEstacion("Unidad Modelo", 210, 290, 1);
        agregarEstacion("Aztlán", 245, 325, 1);
        agregarEstacion("Penitenciaría", 280, 365, 1);
        agregarEstacion("Alfonso Reyes", 280, 410, 1);
        agregarEstacion("Mitras", 280, 455, 1);
        agregarEstacion("Simón Bolívar", 280, 500, 1);
        agregarEstacion("Hospital", 280, 550, 1);
        agregarEstacion("Edison", 330, 550, 1);
        agregarEstacion("Central", 380, 550, 1);
        agregarEstacion("Cuauhtémoc", 435, 550, 1, 2);
        agregarEstacion("Del Golfo", 495, 565, 1);
        agregarEstacion("Félix U. Gómez", 555, 580, 1, 3);
        agregarEstacion("Parque Fundidora", 615, 600, 1);
        agregarEstacion("Y Griega", 675, 620, 1);
        agregarEstacion("Eloy Cavazos", 735, 625, 1);
        agregarEstacion("Lerdo de Tejada", 795, 630, 1);
        agregarEstacion("Exposición", 855, 635, 1);

        unirEstaciones(new String[]{"Talleres", "San Bernabé", "Unidad Modelo", "Aztlán", "Penitenciaría", "Alfonso Reyes", "Mitras", "Simón Bolívar", "Hospital", "Edison", "Central", "Cuauhtémoc", "Del Golfo", "Félix U. Gómez", "Parque Fundidora", "Y Griega", "Eloy Cavazos", "Lerdo de Tejada", "Exposición"}, 1);

        agregarEstacion("Sendero", 560, 130, 2);
        agregarEstacion("Santiago Tapia", 555, 175, 2);
        agregarEstacion("San Nicolás", 545, 225, 2);
        agregarEstacion("Anáhuac", 525, 285, 2);
        agregarEstacion("Universidad", 505, 340, 2);
        agregarEstacion("Niños Héroes", 485, 395, 2);
        agregarEstacion("Regina", 465, 445, 2);
        agregarEstacion("Gral. Anaya", 450, 495, 2);
        agregarEstacion("Alameda", 435, 605, 2);
        agregarEstacion("Fundadores", 435, 655, 2);
        agregarEstacion("Padre Mier", 445, 705, 2);
        agregarEstacion("Gral. I. Zaragoza", 495, 705, 2, 3);

        unirEstaciones(new String[]{"Sendero", "Santiago Tapia", "San Nicolás", "Anáhuac", "Universidad", "Niños Héroes", "Regina", "Gral. Anaya", "Cuauhtémoc", "Alameda", "Fundadores", "Padre Mier", "Gral. I. Zaragoza"}, 2);

        agregarEstacion("Santa Lucía", 530, 680, 3);
        agregarEstacion("Col. Obrera", 545, 630, 3);
        agregarEstacion("Metalúrgicos", 570, 530, 3);
        agregarEstacion("Col. Moderna", 590, 480, 3);
        agregarEstacion("Ruiz Cortines", 630, 445, 3);
        agregarEstacion("Los Ángeles", 670, 415, 3);
        agregarEstacion("Hospital Metropolitano", 710, 385, 3);

        unirEstaciones(new String[]{"Gral. I. Zaragoza", "Santa Lucía", "Col. Obrera", "Félix U. Gómez", "Metalúrgicos", "Col. Moderna", "Ruiz Cortines", "Los Ángeles", "Hospital Metropolitano"}, 3);
    }

    private void agregarEstacion(String nom, int x, int y, int... lins) {
        Estacion e = estaciones.get(nom);
        if (e == null) {
            e = new Estacion(nom, x, y, lins);
            estaciones.put(nom, e);
        } else {
            for (int l : lins) e.lineas.add(l);
        }
    }

    private void unirEstaciones(String[] noms, int lin) {
        for (int i = 0; i < noms.length - 1; i++) {
            Estacion a = estaciones.get(noms[i]);
            Estacion b = estaciones.get(noms[i + 1]);
            conexiones.add(new Conexion(a, b, lin));
            conexiones.add(new Conexion(b, a, lin));
        }
    }

    private void interfaz() {
        setLayout(new BorderLayout());

        JPanel panelArriba = new JPanel();

        txtOrigen = new JTextField("", 14);
        txtDestino = new JTextField("", 16);
        txtHora = new JTextField("00:00", 5);
        chkMovilidadReducida = new JCheckBox("Movilidad Reducida");
        JButton btnBuscar = new JButton("Buscar");

        lblError = new JLabel("");
        lblError.setForeground(Color.RED);

        panelArriba.add(new JLabel("Origen:"));
        panelArriba.add(txtOrigen);
        panelArriba.add(new JLabel("Destino:"));
        panelArriba.add(txtDestino);
        panelArriba.add(new JLabel("Hora:"));
        panelArriba.add(txtHora);
        panelArriba.add(chkMovilidadReducida);
        panelArriba.add(btnBuscar);
        panelArriba.add(lblError);

        add(panelArriba, BorderLayout.NORTH);

        panelMapa = new MapaPanel();
        add(panelMapa, BorderLayout.CENTER);

        JPanel panelAbajo = new JPanel();
        lblResultado = new JLabel("Escribe o haz clic en origen y destino, y pulsa Buscar.");
        panelAbajo.add(lblResultado);
        add(panelAbajo, BorderLayout.SOUTH);

        txtOrigen.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                turnoOrigen = true;
            }
        });

        txtDestino.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                turnoOrigen = false;
            }
        });

        btnBuscar.addActionListener(e -> buscarRutaSimple());
    }

    private Estacion buscarEstacionPorNombre(String texto) {
        String limpio = texto.trim();
        for (Estacion est : estaciones.values()) {
            if (est.nombre.equalsIgnoreCase(limpio)) {
                return est;
            }
        }
        return null;
    }

    private void buscarRutaSimple() {
        lblError.setText("");

        Estacion origen = buscarEstacionPorNombre(txtOrigen.getText());
        Estacion destino = buscarEstacionPorNombre(txtDestino.getText());

        if (origen == null || destino == null) {
            rutaActual = new ArrayList<>();
            lblError.setText("Estación no encontrada.");
            lblResultado.setText("");
            panelMapa.repaint();
            return;
        }

        int hora = 12;
        int minuto = 0;
        try {
            String[] partes = txtHora.getText().split(":");
            hora = Integer.parseInt(partes[0]);
            minuto = Integer.parseInt(partes[1]);
        } catch (Exception ex) {
            rutaActual = new ArrayList<>();
            lblError.setText("Hora incorrecta (ej: 08:30).");
            lblResultado.setText("");
            panelMapa.repaint();
            return;
        }

        int minutosTotales = hora * 60 + minuto;

        if (minutosTotales >= 30 && minutosTotales < 300) {
            rutaActual = new ArrayList<>();
            lblError.setText("Metro cerrado (00:30 - 05:00).");
            lblResultado.setText("");
            panelMapa.repaint();
            return;
        }

        boolean horaPunta = false;
        if ((minutosTotales >= 420 && minutosTotales < 540) || (minutosTotales >= 1020 && minutosTotales < 1140)) {
            horaPunta = true;
        }

        boolean minusvalido = chkMovilidadReducida.isSelected();
        rutaActual = calcularRuta(origen, destino, horaPunta, minusvalido);

        int transbordos = 0;
        int lineaAnterior = -1;
        for (int i = 0; i < rutaActual.size(); i++) {
            int lineaActual = rutaActual.get(i).lineaLlegada;
            if (lineaAnterior != -1 && lineaActual != -1 && lineaAnterior != lineaActual) {
                transbordos++;
            }
            if (lineaActual != -1) {
                lineaAnterior = lineaActual;
            }
        }

        double minPorTramo = 2.5;
        double minPorTransbordo = 4.0;
        String textoHorario = "Hora normal";
        if (horaPunta) {
            minPorTramo = 3.0;
            minPorTransbordo = 6.0;
            textoHorario = "Hora punta";
        }

        String textoMinusvalido = "";
        if (minusvalido) {
            minPorTransbordo = minPorTransbordo + 4.0;
            textoMinusvalido = " | Movilidad Reducida";
        }

        int tiempoTotal = (int) Math.ceil((rutaActual.size() - 1) * minPorTramo + transbordos * minPorTransbordo) + retrasoClima;
        String textoClima = " | Clima: " + climaActual;
        if (retrasoClima > 0) textoClima = textoClima + " (+" + retrasoClima + " min)";

        double costeG = 0.0;
        if (!rutaActual.isEmpty()) costeG = rutaActual.get(rutaActual.size() - 1).g;

        int llegadaTotal = (minutosTotales + tiempoTotal) % 1440;
        int horaLlegada = llegadaTotal / 60;
        int minLlegada = llegadaTotal % 60;
        String textoLlegada = String.format("%02d:%02d", horaLlegada, minLlegada);
        lblResultado.setText("Estaciones: " + rutaActual.size() + " | Transbordos: " + transbordos
                + " | Tiempo: " + tiempoTotal + " min aprox | Llegada: " + textoLlegada
                + " | Coste (g): " + String.format("%.1f", costeG)
                + " | " + textoHorario + textoMinusvalido + textoClima);
        panelMapa.repaint();
    }

    class MapaPanel extends JPanel {

        private final Color COLOR_L1 = new Color(245, 166, 35);
        private final Color COLOR_L2 = new Color(86, 177, 72);
        private final Color COLOR_L3 = new Color(228, 58, 34);
        private final Image logoMetrorrey = cargarImagen("50806.png");
        private Image iconoClima;
        private double ultimaScale = 1.0;
        private double ultimoTx = 0.0;
        private double ultimoTy = 0.0;

        MapaPanel() {
            setBackground(FONDO_MAPA);
            if (climaActual.equals("Lluvia")) iconoClima = cargarImagen("lluvia.png");

            else if(climaActual.equals("Tormenta")) iconoClima = cargarImagen("tormenta.png");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    seleccionarEstacionConClic(e.getX(), e.getY());
                }
            });
        }

        private Image cargarImagen(String nombreArchivo) {
            java.net.URL url = getClass().getResource("/" + nombreArchivo);
            if (url != null) return new ImageIcon(url).getImage();
            String[] rutas = {nombreArchivo, "src/" + nombreArchivo, "../" + nombreArchivo};
            for (int i = 0; i < rutas.length; i++) {
                java.io.File archivo = new java.io.File(rutas[i]);
                if (archivo.exists()) return new ImageIcon(archivo.getAbsolutePath()).getImage();
            }
            return null;
        }

        private void seleccionarEstacionConClic(int ratonX, int ratonY) {
            double mapaX = (ratonX - ultimoTx) / ultimaScale;
            double mapaY = (ratonY - ultimoTy) / ultimaScale;
            Estacion masCercana = null;
            double minDistancia = 22.0;

            for (Estacion est : estaciones.values()) {
                double dx = est.x - mapaX;
                double dy = est.y - mapaY;
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist <= minDistancia) {
                    minDistancia = dist;
                    masCercana = est;
                }
            }

            if (masCercana != null) {
                if (turnoOrigen) {
                    txtOrigen.setText(masCercana.nombre);
                    turnoOrigen = false;
                } else {
                    txtDestino.setText(masCercana.nombre);
                    turnoOrigen = true;
                }
            }
        }

        private Color colorLinea(int linea) {
            if (linea == 1) return COLOR_L1;
            if (linea == 2) return COLOR_L2;
            if (linea == 3) return COLOR_L3;
            return Color.GRAY;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            dibujarLeyenda(g2);
            dibujarAutores(g2);
            dibujarLogo(g2);
            dibujarTiempo(g2);

            double minX = 40;
            double maxX = 960;
            double minY = 100;
            double maxY = 740;
            double margenIzq = 40;
            double areaW = Math.max(400, getWidth() - margenIzq - 40);
            double areaH = Math.max(300, getHeight() - 40);
            ultimaScale = Math.min(areaW / (maxX - minX), areaH / (maxY - minY));

            ultimoTx = margenIzq + (areaW - (maxX - minX) * ultimaScale) / 2.0 - minX * ultimaScale;
            ultimoTy = 20 + (areaH - (maxY - minY) * ultimaScale) / 2.0 - minY * ultimaScale;

            g2.translate(ultimoTx, ultimoTy);
            g2.scale(ultimaScale, ultimaScale);

            g2.setStroke(new BasicStroke(6.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < conexiones.size(); i++) {
                Conexion c = conexiones.get(i);
                g2.setColor(colorLinea(c.linea));
                g2.drawLine(c.origen.x, c.origen.y, c.destino.x, c.destino.y);
            }

            if (rutaActual.size() > 1) {
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setColor(Color.BLACK);
                for (int i = 0; i < rutaActual.size() - 1; i++) {
                    Estacion a = rutaActual.get(i).estacion;
                    Estacion b = rutaActual.get(i + 1).estacion;
                    g2.drawLine(a.x, a.y, b.x, b.y);
                }
            }

            HashSet<Estacion> enRuta = new HashSet<>();
            for (int i = 0; i < rutaActual.size(); i++) {
                enRuta.add(rutaActual.get(i).estacion);
            }

            Font fuenteNormal = new Font("SansSerif", Font.PLAIN, 11);
            Font fuenteRuta = new Font("SansSerif", Font.BOLD, 13);

            for (Estacion est : estaciones.values()) {
                boolean esTransbordo = est.lineas.size() > 1;
                boolean estaEnRuta = enRuta.contains(est);
                int radio = 7;
                if (esTransbordo) radio = 11;
                if (esTransbordo) {
                    g2.setColor(Color.WHITE);
                    g2.fillOval(est.x - radio, est.y - radio, radio * 2, radio * 2);
                    g2.setColor(AZUL_MARINO);
                    g2.setStroke(new BasicStroke(3f));
                    g2.drawOval(est.x - radio, est.y - radio, radio * 2, radio * 2);
                } 
                else {
                    g2.setColor(colorLinea(est.lineas.iterator().next()));
                    g2.fillOval(est.x - radio, est.y - radio, radio * 2, radio * 2);
                    g2.setColor(AZUL_MARINO);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawOval(est.x - radio, est.y - radio, radio * 2, radio * 2);
                }
                if (estaEnRuta) {
                    g2.setColor(Color.BLACK);
                    g2.fillOval(est.x - 3, est.y - 3, 6, 6);
                    g2.setFont(fuenteRuta);
                } 
                else {
                    g2.setColor(AZUL_MARINO);
                    g2.setFont(fuenteNormal);
                }

                int w = g2.getFontMetrics().stringWidth(est.nombre);
                int ox = 15;
                int oy = 4;
                if (est.nombre.equals("Penitenciaría") || est.nombre.equals("Alfonso Reyes") || est.nombre.equals("Mitras")|| est.nombre.equals("Simón Bolívar") || est.nombre.equals("Hospital")) {
                    ox = -w - 14;
                } 
                else if (est.nombre.equals("Edison") || est.nombre.equals("Eloy Cavazos")) {
                    ox = -w / 2;
                    oy = -16;
                } 
                else if (est.nombre.equals("Central") || est.nombre.equals("Del Golfo")|| est.nombre.equals("Y Griega") || est.nombre.equals("Lerdo de Tejada")) {
                    ox = -w / 2;
                    oy = 25;
                } 
                else if (est.nombre.equals("Cuauhtémoc") || est.nombre.equals("Félix U. Gómez")) {
                    ox = 16;
                    oy = -14;
                } 
                else if (est.nombre.equals("Parque Fundidora")) {
                    ox = 4;
                    oy = -15;
                } 
                else if (est.nombre.equals("Santiago Tapia") || est.nombre.equals("San Nicolás") || est.nombre.equals("Anáhuac")|| est.nombre.equals("Universidad") || est.nombre.equals("Niños Héroes") || est.nombre.equals("Regina")|| est.nombre.equals("Gral. Anaya") || est.nombre.equals("Alameda") || est.nombre.equals("Fundadores")) {
                    ox = -w - 13;
                } 
                else if (est.nombre.equals("Padre Mier")) {
                    ox = -w - 13;
                    oy = 6;
                } 
                else if (est.nombre.equals("Gral. I. Zaragoza")) {
                    ox = -w / 2 + 6;
                    oy = 26;
                }
                g2.drawString(est.nombre, est.x + ox, est.y + oy);
            }
        }

        private void dibujarLogo(Graphics2D g2) {
            if (logoMetrorrey != null) {
                int anchoLogo = 165;
                int altoLogo = 110;
                int x = getWidth() - anchoLogo - 20;
                int y = 15;
                g2.drawImage(logoMetrorrey, x, y, anchoLogo, altoLogo, this);
            }
        }

        private void dibujarTiempo(Graphics2D g2) {
            if (iconoClima != null) {
                int tam = 50;
                int x = getWidth() - 175;
                int y = 370;
                g2.drawImage(iconoClima, x, y, tam, tam, this);
                g2.setColor(AZUL_MARINO);
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                g2.drawString(climaActual + " (+" + retrasoClima + " min)", x + tam + 8, y + 30);
            }
        }

        private void dibujarLeyenda(Graphics2D g2) {
            int x = 15;
            int y0 = 15;
            int w = 135;
            int h = 115;

            g2.setColor(Color.WHITE);
            g2.fillRect(x, y0, w, h);
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRect(x, y0, w, h);

            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.drawString("LEYENDA", x + 10, y0 + 18);

            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            int y = y0 + 38;
            Color[] colores = {COLOR_L1, COLOR_L2, COLOR_L3, Color.BLACK};
            String[] textos = {"Línea 1", "Línea 2", "Línea 3", "Ruta"};

            for (int i = 0; i < colores.length; i++) {
                g2.setColor(colores[i]);
                g2.fillRect(x + 10, y - 8, 18, 6);
                g2.setColor(Color.BLACK);
                g2.drawString(textos[i], x + 36, y);
                y += 20;
            }
        }

        private void dibujarAutores(Graphics2D g2) {
            int x = getWidth() - 160;
            int y0 = 170;
            int w = 135;
            int h = 155;

            g2.setColor(Color.WHITE);
            g2.fillRect(x, y0, w, h);
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRect(x, y0, w, h);

            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.drawString("AUTORES", x + 10, y0 + 18);

            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            int y = y0 + 38;
            String[] textos = {"JUAN", "TIRSO", "JACOBO.M", "JACOBO.L", "CARLOS", "DANIEL"};
            for (int i = 0; i < textos.length; i++) {
                g2.setColor(Color.black);
                g2.fillRect(x + 10, y - 8, 5, 5);
                g2.setColor(Color.BLACK);
                g2.drawString(textos[i], x + 25, y);
                y += 20;
            }
        }
    }

    public static void main(String[] args) {
        MetrorreyApp app = new MetrorreyApp();
        app.setVisible(true);
    }
}
