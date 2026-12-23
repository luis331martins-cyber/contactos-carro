package pt.contactos.carro;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Junta o que se consegue saber das apps de Bluetooth do rádio, para descobrir como lhes pedir uma chamada.
 * Leva só os programas do fabricante: nem contactos, nem conta. Também serve o ficheiro à app para onde for partilhado.
 */
public class Estudo extends ContentProvider {
  static final Uri FICHEIRO = Uri.parse("content://pt.contactos.carro.estudo/bluetooth-do-radio.zip");
  /** Do fabricante; o com.android.bluetooth é o do Android, que já se conhece. */
  private static final String NOMES = "(?i)(?!com\\.android\\.|com\\.google\\.).*([._]bt|bluetooth|btphone).*";
  private static final Pattern TEXTO = Pattern.compile("[\\x20-\\x7e]{6,120}");

  private static File zip(Context c) { return new File(c.getCacheDir(), "bluetooth-do-radio.zip"); }

  /** Cria o ficheiro e devolve o resumo para o ecrã; null se não houver nenhuma app dessas. */
  static String fazer(Context c) throws IOException {
    PackageManager p = c.getPackageManager();
    StringBuilder s = new StringBuilder();
    try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip(c)))) {
      for (PackageInfo i : p.getInstalledPackages(0)) {
        if (!i.packageName.matches(NOMES) || i.packageName.equals(c.getPackageName())) continue;
        s.append(i.packageName).append(' ').append(i.versionName).append('\n');
        try {
          PackageInfo t = p.getPackageInfo(i.packageName, PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES | PackageManager.GET_RECEIVERS | PackageManager.GET_PROVIDERS);
          abertos(s, "ecrã", t.activities);
          abertos(s, "serviço", t.services);
          abertos(s, "recetor", t.receivers);
          abertos(s, "dados", t.providers);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { s.append("  sem detalhes: ").append(e.getClass().getSimpleName()).append('\n'); }
        Set<String> pistas = new TreeSet<>();
        if (i.applicationInfo != null && i.applicationInfo.sourceDir != null) {
          File apk = new File(i.applicationInfo.sourceDir);
          try { doApk(apk, i.packageName, z, pistas); } catch (IOException e) { s.append("  programa fechado: ").append(e.getClass().getSimpleName()).append('\n'); }
          // em muitos rádios o código está fora do APK, já compilado
          File[] oat = new File(apk.getParentFile(), "oat").listFiles();
          if (oat != null) for (File d : oat) {
            File[] f = d.listFiles();
            if (f != null) for (File x : f) if (x.getName().endsWith(".vdex")) try (InputStream e = new FileInputStream(x)) {
              guardar(z, i.packageName + "/" + d.getName() + "-" + x.getName(), ler(e), pistas);
            } catch (IOException e) { s.append("  código fechado: ").append(x.getName()).append('\n'); }
          }
        }
        for (String x : pistas) s.append("  · ").append(x).append('\n');
        s.append('\n');
      }
      z.putNextEntry(new ZipEntry("resumo.txt"));
      z.write(s.toString().getBytes("UTF-8"));
      z.closeEntry();
    }
    return s.length() == 0 ? null : s.toString();
  }

  /** Só o que as outras apps podem chamar. */
  private static void abertos(StringBuilder s, String tipo, ComponentInfo[] l) {
    if (l != null) for (ComponentInfo x : l) if (x.exported) {
      String a = x instanceof ActivityInfo ? ((ActivityInfo) x).permission : x instanceof ServiceInfo ? ((ServiceInfo) x).permission : null;
      s.append("  ").append(tipo).append(": ").append(x.name).append(a == null ? "" : " [" + a + "]").append('\n');
    }
  }

  private static void doApk(File apk, String nome, ZipOutputStream z, Set<String> pistas) throws IOException {
    try (ZipFile f = new ZipFile(apk)) {
      for (Enumeration<? extends ZipEntry> e = f.entries(); e.hasMoreElements(); ) {
        ZipEntry x = e.nextElement();
        if (!x.getName().equals("AndroidManifest.xml") && !x.getName().matches("classes\\d*\\.dex")) continue;
        try (InputStream i = f.getInputStream(x)) { guardar(z, nome + "/" + x.getName(), ler(i), pistas); }
      }
    }
  }

  private static void guardar(ZipOutputStream z, String nome, byte[] b, Set<String> pistas) throws IOException {
    z.putNextEntry(new ZipEntry(nome));
    z.write(b);
    z.closeEntry();
    if (nome.endsWith(".xml")) return;
    Matcher m = TEXTO.matcher(new String(b, "ISO-8859-1"));
    while (m.find() && pistas.size() < 150) {
      String t = m.group().trim();
      if (t.matches("(?i)[a-z][\\w]*(\\.[\\w]+){2,}") && t.matches("(?i).*(dial|call|phone|hfp|[._]bt).*") && !t.matches("(android\\.(telephony|telecom|bluetooth|intent|permission|provider)|androidx?\\.(support|core|appcompat)|java|kotlin|com\\.google)\\b.*")) pistas.add(t);
    }
  }

  private static byte[] ler(InputStream i) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] x = new byte[65536];
    for (int n; (n = i.read(x)) > 0; ) { if (o.size() + n > 40000000) throw new IOException("grande demais"); o.write(x, 0, n); }
    return o.toByteArray();
  }

  @Override public boolean onCreate() { return true; }
  @Override public ParcelFileDescriptor openFile(Uri u, String m) throws FileNotFoundException {
    if (!FICHEIRO.equals(u) || !"r".equals(m)) throw new FileNotFoundException();
    return ParcelFileDescriptor.open(zip(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
  }
  @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
    MatrixCursor c = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
    if (FICHEIRO.equals(u)) c.addRow(new Object[] {zip(getContext()).getName(), zip(getContext()).length()});
    return c;
  }
  @Override public String getType(Uri u) { return "application/zip"; }
  @Override public Uri insert(Uri u, ContentValues v) { return null; }
  @Override public int delete(Uri u, String s, String[] a) { return 0; }
  @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
