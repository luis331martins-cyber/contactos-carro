package pt.contactos.carro;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONException;
import org.json.JSONObject;

/** Vê se há uma versão nova do Alô e instala-a. O Android só aceita a atualização se vier assinada com a mesma chave. */
final class Versao {
  static final String RESULTADO = "pt.contactos.carro.INSTALACAO";
  static String endereco = "https://luis331martins-cyber.github.io/contactos-carro/";
  final int codigo;
  final String nome;
  private Versao(int c, String n) { codigo = c; nome = n; }

  static PackageInfo minha(Context c) {
    try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); }
    catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
  }

  /** A versão publicada, ou null se esta já for a mais recente. */
  static Versao nova(Context c) throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    copiar(endereco + "versao.json?t=" + System.currentTimeMillis(), b, 10000);
    try {
      JSONObject j = new JSONObject(b.toString("UTF-8"));
      return j.getInt("codigo") > minha(c).versionCode ? new Versao(j.getInt("codigo"), j.getString("nome")) : null;
    } catch (JSONException e) { throw new IOException(e); }
  }

  /** Descarrega e entrega ao instalador do Android, que responde para RESULTADO. */
  void instalar(Context c) throws IOException {
    File f = new File(c.getCacheDir(), "alo.apk");
    try {
      try (OutputStream o = new FileOutputStream(f)) { copiar(endereco + "ContactosCarro.apk?v=" + codigo, o, 50000000); }
      PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
      // logo depois de publicar, a internet pode ainda dar o ficheiro antigo
      if (p == null || !p.packageName.equals(c.getPackageName()) || p.versionCode != codigo) throw new IOException("ficheiro errado");
      PackageInstaller i = c.getPackageManager().getPackageInstaller();
      PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
      q.setAppPackageName(c.getPackageName());
      int n = i.createSession(q);
      try (PackageInstaller.Session s = i.openSession(n)) {
        try (InputStream e = new FileInputStream(f); OutputStream o = s.openWrite("alo", 0, f.length())) {
          byte[] x = new byte[65536];
          for (int k; (k = e.read(x)) > 0; ) o.write(x, 0, k);
          s.fsync(o);
        }
        int bandeiras = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        s.commit(PendingIntent.getBroadcast(c, n, new Intent(RESULTADO).setPackage(c.getPackageName()), bandeiras).getIntentSender());
      } catch (IOException | RuntimeException e) { i.abandonSession(n); throw e; }
    } finally { f.delete(); }
  }

  private static void copiar(String u, OutputStream o, int maximo) throws IOException {
    HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
    h.setConnectTimeout(15000);
    h.setReadTimeout(30000);
    try (InputStream i = h.getInputStream()) {
      byte[] x = new byte[65536];
      int total = 0;
      for (int n; (n = i.read(x)) > 0; ) { if ((total += n) > maximo) throw new IOException("grande demais"); o.write(x, 0, n); }
    } finally { h.disconnect(); }
  }
}
