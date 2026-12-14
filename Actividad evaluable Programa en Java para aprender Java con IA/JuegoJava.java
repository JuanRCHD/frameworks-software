import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;

/**
 * Juego de consola para aprender comandos y conceptos de Java.
 */
public class JuegoJava {

    // ---------- Reglas del juego (puedes cambiarlas) ----------
    static final int VIDAS_INICIALES = 3;
    static final int META_INICIAL = 150;
    static final int AUMENTO_META = 50;
    static final int COSTO_PISTA = 5;
    static final int COSTO_COMODIN = 30;
    static final int CASTIGO_ERROR = 2;
    static final int PUNTOS_OPCION_MULTIPLE = 3;

    static final String LINEA = "--------------------------------------------------------------------------------------";

    /** Una pregunta puede ser de ordenar o de opción múltiple. */
    static class Pregunta {
        final boolean esOrdenar;
        final String texto;
        final String[] partes; // Ordenar: en el orden correcto. Opción múltiple: la primera es la correcta.
        final String comando;  // Línea correcta o respuesta correcta.

        Pregunta(boolean esOrdenar, String texto, String comando, String[] partes) {
            this.esOrdenar = esOrdenar;
            this.texto = texto;
            this.comando = comando;
            this.partes = partes;
        }
    }

    enum Resultado { SIGUIENTE, GANO, SIN_VIDAS }

    // ---------- Estado del jugador ----------
    static int rondasGanadas = 0;
    static int meta = META_INICIAL;
    static int comodines = 0;
    static int racha = 0;
    static int puntos = 0;
    static int vidas = VIDAS_INICIALES;

    static final List<Pregunta> banco = new ArrayList<>();
    static final List<Pregunta> mazo = new ArrayList<>();
    static Pregunta anterior = null;

    static Scanner entrada;
    static PrintStream salida;

    public static void main(String[] args) throws UnsupportedEncodingException {
        salida = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
        entrada = new Scanner(System.in);
        cargarPreguntas();

        while (mostrarMenu()) {
            jugarPartida();
        }
        salida.println("¡Hasta luego! Sigue practicando Java.");
    }

    // ==================== MENÚ Y PARTIDA ====================

    static boolean mostrarMenu() {
        while (true) {
            salida.println(LINEA);
            salida.println("Menú de inicio");
            salida.println("Rondas ganadas: " + rondasGanadas);
            salida.println("Puntos para ganar la ronda: " + meta);
            salida.println("Comodines guardados: " + comodines);
            salida.println("Comandos: p = pista (" + COSTO_PISTA + " pts) | c = comodín (gratis si tienes, si no "
                    + COSTO_COMODIN + " pts) | gg = cobrar la victoria");
            salida.print("Deseas iniciar? Y/N ");
            String r = leer();
            if (r.equalsIgnoreCase("y")) return true;
            if (r.equalsIgnoreCase("n")) return false;
            salida.println("Escribe Y o N.");
        }
    }

    static void jugarPartida() {
        puntos = 0;
        vidas = VIDAS_INICIALES;

        while (true) {
            Resultado resultado = jugarPregunta(siguientePregunta());
            if (resultado == Resultado.GANO) return;
            if (resultado == Resultado.SIN_VIDAS) {
                salida.println(LINEA);
                salida.println("GAME OVER. Te quedaste sin vidas.");
                salida.println("Perdiste tu racha de " + rondasGanadas + " rondas ganadas. La meta vuelve a "
                        + META_INICIAL + ".");
                rondasGanadas = 0;
                meta = META_INICIAL;
                comodines = 0;
                racha = 0;
                return;
            }
        }
    }

    /** Saca preguntas sin repetir hasta que se hayan usado todas. */
    static Pregunta siguientePregunta() {
        if (mazo.isEmpty()) {
            mazo.addAll(banco);
            Collections.shuffle(mazo);
            // Evita repetir la misma pregunta dos veces seguidas al barajar de nuevo
            if (mazo.get(0) == anterior) Collections.swap(mazo, 0, mazo.size() - 1);
        }
        anterior = mazo.remove(0);
        return anterior;
    }

    // ==================== UNA PREGUNTA ====================

    static Resultado jugarPregunta(Pregunta p) {
        List<String> opciones = new ArrayList<>(Arrays.asList(p.partes));
        do {
            Collections.shuffle(opciones);
        } while (p.esOrdenar && String.join("", opciones).equals(String.join("", p.partes)));

        List<Integer> pistas = new ArrayList<>(); // números revelados (ordenar)
        mostrarPregunta(p, opciones, pistas);

        while (true) {
            salida.print(p.esOrdenar ? "Ordénalos: " : "Respuesta: ");
            String r = leer().toLowerCase();

            if (r.equals("gg")) {
                if (puntos >= meta) {
                    ganarPartida();
                    return Resultado.GANO;
                }
                salida.println("Tienes " + puntos + " puntos. Te faltan " + (meta - puntos) + " para ganar.");
            } else if (r.equals("p")) {
                if (pedirPista(p, opciones, pistas)) mostrarPregunta(p, opciones, pistas);
            } else if (r.equals("c")) {
                if (usarComodin(p)) return Resultado.SIGUIENTE;
            } else {
                Boolean correcta = evaluar(p, opciones, r);
                if (correcta == null) {
                    salida.println(p.esOrdenar
                            ? "Entrada no válida. Usa cada número del 1 al " + opciones.size()
                              + " una sola vez, separados por espacios (o p, c, gg)."
                            : "Entrada no válida. Escribe un número del 1 al " + opciones.size() + " (o p, c, gg).");
                    continue; // un error de dedo no quita vidas
                }
                return calificar(p, correcta);
            }
        }
    }

    static void mostrarPregunta(Pregunta p, List<String> opciones, List<Integer> pistas) {
        salida.println(LINEA);
        salida.println(String.join("", Collections.nCopies(vidas, "❤")));
        salida.println("RACHA: " + racha + "  (x" + multiplicador(racha) + ")");
        salida.println("Puntos: " + puntos + " / " + meta);
        if (puntos >= meta) salida.println("¡Ya alcanzaste la meta! Escribe gg para ganar.");
        salida.println((p.esOrdenar ? "Pista: " : "Pregunta: ") + p.texto);
        salida.println();
        for (int i = 0; i < opciones.size(); i++) {
            salida.println((i + 1) + ". " + opciones.get(i));
        }
        if (!pistas.isEmpty()) {
            StringBuilder sb = new StringBuilder("Ayuda, el orden empieza así:");
            for (int n : pistas) sb.append(' ').append(n);
            salida.println(sb);
        }
        salida.println();
    }

    /** Devuelve true si la pista se compró. */
    static boolean pedirPista(Pregunta p, List<String> opciones, List<Integer> pistas) {
        boolean quedanPistas = p.esOrdenar ? pistas.size() < p.partes.length - 2 : opciones.size() > 2;
        if (!quedanPistas) {
            salida.println("Ya no hay más pistas para esta pregunta.");
            return false;
        }
        if (puntos < COSTO_PISTA) {
            salida.println("Necesitas " + COSTO_PISTA + " puntos para una pista. Tienes " + puntos + ".");
            return false;
        }
        puntos -= COSTO_PISTA;

        if (p.esOrdenar) {
            String buscada = p.partes[pistas.size()];
            for (int i = 0; i < opciones.size(); i++) {
                if (opciones.get(i).equals(buscada) && !pistas.contains(i + 1)) {
                    pistas.add(i + 1);
                    break;
                }
            }
        } else {
            List<String> incorrectas = new ArrayList<>(opciones);
            incorrectas.remove(p.comando);
            Collections.shuffle(incorrectas);
            opciones.remove(incorrectas.get(0));
        }
        salida.println("Pista comprada (-" + COSTO_PISTA + " puntos).");
        return true;
    }

    /** Salta la pregunta sin perder la racha. */
    static boolean usarComodin(Pregunta p) {
        if (comodines > 0) {
            comodines--;
            salida.println("Usaste un comodín gratis. Te quedan " + comodines + ".");
        } else if (puntos >= COSTO_COMODIN) {
            puntos -= COSTO_COMODIN;
            salida.println("Compraste un comodín (-" + COSTO_COMODIN + " puntos).");
        } else {
            salida.println("No tienes comodines y necesitas " + COSTO_COMODIN + " puntos. Tienes " + puntos + ".");
            return false;
        }
        salida.println("Pregunta saltada. Tu racha sigue en " + racha + ". La respuesta era: " + p.comando);
        return true;
    }

    /** true = correcta, false = incorrecta, null = entrada no válida. */
    static Boolean evaluar(Pregunta p, List<String> opciones, String r) {
        int n = opciones.size();
        if (!p.esOrdenar) {
            int num = aNumero(r);
            if (num < 1 || num > n) return null;
            return opciones.get(num - 1).equals(p.comando);
        }

        // Acepta "3 1 2 4", "3,1,2,4" o "3124"
        String[] trozos = r.split("[\\s,]+");
        if (trozos.length == 1 && r.length() == n && n <= 9) trozos = r.split("");
        if (trozos.length != n) return null;

        boolean[] usado = new boolean[n];
        StringBuilder armado = new StringBuilder();
        for (String t : trozos) {
            int num = aNumero(t);
            if (num < 1 || num > n || usado[num - 1]) return null;
            usado[num - 1] = true;
            armado.append(opciones.get(num - 1));
        }
        // Se compara el texto, así dos partes iguales se pueden intercambiar
        return armado.toString().equals(String.join("", p.partes));
    }

    static Resultado calificar(Pregunta p, boolean correcta) {
        String solucion = p.esOrdenar ? p.comando + " es el comando buscado" : p.comando + " es la respuesta";

        if (correcta) {
            racha++;
            int base = p.esOrdenar ? p.partes.length : PUNTOS_OPCION_MULTIPLE;
            int ganados = base * multiplicador(racha);
            puntos += ganados;
            salida.println();
            salida.println("CORRECTO " + solucion);
            salida.println();
            salida.println("Ganaste " + ganados + " puntos (" + base + " x" + multiplicador(racha) + ")");
            salida.println("Puntos totales: " + puntos + " | Racha: " + racha);
            return Resultado.SIGUIENTE;
        }

        int perdidos = Math.min(CASTIGO_ERROR, puntos); // los puntos nunca bajan de 0
        puntos -= perdidos;
        vidas--;
        racha = 0;
        salida.println();
        salida.println("INCORRECTO " + solucion);
        salida.println("Perdiste " + perdidos + " puntos y 1 vida. La racha vuelve a 0.");
        salida.println("Puntos totales: " + puntos);
        return vidas == 0 ? Resultado.SIN_VIDAS : Resultado.SIGUIENTE;
    }

    static void ganarPartida() {
        rondasGanadas++;
        comodines++;
        meta += AUMENTO_META;
        salida.println(LINEA);
        salida.println("¡GG! Ganaste la ronda con " + puntos + " puntos.");
        salida.println("Recibes 1 comodín. La siguiente meta es de " + meta + " puntos.");
    }

    // ==================== UTILIDADES ====================

    static int multiplicador(int r) {
        if (r >= 10) return 3;
        if (r >= 4) return 2;
        return 1;
    }

    static int aNumero(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static String leer() {
        if (!entrada.hasNextLine()) {
            salida.println();
            System.exit(0);
        }
        return entrada.nextLine().trim();
    }

    // ==================== BANCO DE PREGUNTAS ====================

    /** Las partes se escriben en el orden correcto; el juego las revuelve. */
    static void ordenar(String pista, String comando, String... partes) {
        banco.add(new Pregunta(true, pista, comando, partes));
    }

    /** La primera opción es la correcta; el juego las revuelve. */
    static void opcion(String pregunta, String... opciones) {
        banco.add(new Pregunta(false, pregunta, opciones[0], opciones));
    }

    static void cargarPreguntas() {
        ordenar("Poner un texto en un campo de texto", "textField.setText(\"Hola mundo\");",
                "textField", ".setText", "(\"Hola mundo\")", ";");
        ordenar("Imprimir un mensaje en consola", "System.out.println(\"Hola\");",
                "System", ".out", ".println", "(\"Hola\")", ";");
        ordenar("Declarar una variable entera", "int edad = 20;",
                "int", " edad", " =", " 20", ";");
        ordenar("Declarar una cadena de texto", "String nombre = \"Ana\";",
                "String", " nombre", " =", " \"Ana\"", ";");
        ordenar("Declarar un número con decimales", "double precio = 9.99;",
                "double", " precio", " =", " 9.99", ";");
        ordenar("Crear un objeto para leer del teclado", "Scanner sc = new Scanner(System.in);",
                "Scanner", " sc", " =", " new", " Scanner", "(System.in)", ";");
        ordenar("Leer un número entero con el Scanner sc", "int n = sc.nextInt();",
                "int n", " =", " sc", ".nextInt", "()", ";");
        ordenar("Escribir el método principal", "public static void main(String[] args)",
                "public", " static", " void", " main", "(String[] args)");
        ordenar("Declarar una clase pública", "public class Persona {",
                "public", " class", " Persona", " {");
        ordenar("Crear un arreglo de 5 enteros", "int[] numeros = new int[5];",
                "int[]", " numeros", " =", " new", " int[5]", ";");
        ordenar("Crear una lista de textos", "ArrayList<String> lista = new ArrayList<>();",
                "ArrayList<String>", " lista", " =", " new", " ArrayList<>()", ";");
        ordenar("Agregar un elemento a una lista", "lista.add(\"Java\");",
                "lista", ".add", "(\"Java\")", ";");
        ordenar("Obtener el largo de un texto", "int largo = texto.length();",
                "int largo", " =", " texto", ".length()", ";");
        ordenar("Comparar el contenido de dos textos", "if (clave.equals(\"123\")) {",
                "if (", "clave", ".equals", "(\"123\")", ") {");
        ordenar("Repetir algo 10 veces", "for (int i = 0; i < 10; i++)",
                "for (", "int i = 0;", " i < 10;", " i++", ")");
        ordenar("Importar la clase Scanner", "import java.util.Scanner;",
                "import", " java", ".util", ".Scanner", ";");
        ordenar("Convertir un texto a número entero", "int x = Integer.parseInt(\"42\");",
                "int x =", " Integer", ".parseInt", "(\"42\")", ";");
        ordenar("Generar un número aleatorio entre 0 y 1", "double r = Math.random();",
                "double r", " =", " Math", ".random()", ";");
        ordenar("Mostrar una ventana con un mensaje", "JOptionPane.showMessageDialog(null, \"Listo\");",
                "JOptionPane", ".showMessageDialog", "(null, ", "\"Listo\")", ";");
        ordenar("Devolver el resultado de una suma", "return a + b;",
                "return", " a", " +", " b", ";");

        opcion("¿Qué tipo de dato guarda verdadero o falso?", "boolean", "int", "String", "char");
        opcion("¿Qué palabra se usa para heredar de otra clase?", "extends", "implements", "inherits", "import");
        opcion("¿Qué palabra crea un nuevo objeto?", "new", "create", "class", "this");
        opcion("¿Cuál es el primer índice de un arreglo?", "0", "1", "-1", "Depende de su tamaño");
        opcion("¿Qué instrucción sale de un ciclo?", "break", "continue", "exit", "stop");
        opcion("¿Qué significa que un método sea void?", "No devuelve ningún valor", "No recibe parámetros",
                "Es privado", "No se puede llamar");
        opcion("¿Qué es un constructor?", "Un método especial que inicializa un objeto",
                "Una variable que no cambia", "Un tipo de ciclo", "Un archivo compilado");
        opcion("¿Qué palabra declara una constante?", "final", "const", "static", "fixed");
        opcion("¿Qué modificador limita el acceso a la misma clase?", "private", "public", "protected", "static");
        opcion("¿Qué bloque atrapa una excepción?", "catch", "try", "throw", "finally");
        opcion("¿Qué operador compara si dos enteros son iguales?", "==", "=", "!=", "=>");
        opcion("¿Cuánto da 7 / 2 si ambos son int?", "3", "3.5", "4", "1");
        opcion("¿Qué es el encapsulamiento?", "Ocultar los datos y controlar su acceso",
                "Crear muchas clases", "Repetir código en un ciclo", "Convertir tipos de datos");
        opcion("¿Qué programa compila un archivo .java?", "javac", "java", "jar", "javadoc");
    }
}
