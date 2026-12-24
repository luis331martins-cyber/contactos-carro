package pt.contactos.carro;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** O que o rádio deixa fazer com as chamadas, e o que aconteceu nas últimas. Vai para a conta, para se ler no iPhone. Não leva números nem nomes. */
final class Relatorio {
  private static final int LINHAS = 40;
  private static SharedPreferences p(Context c) { return c.getSharedPreferences("diario", Context.MODE_PRIVATE); }

  static synchronized void nota(Context c, String t) {
    String[] l = (p(c).getString("linhas", "") + new SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT).format(new Date()) + "  " + t + "\n").split("\n");
    StringBuilder s = new StringBuilder();
    for (int i = Math.max(0, l.length - LINHAS); i < l.length; i++) s.append(l[i]).append('\n');
    p(c).edit().putString("linhas", s.toString()).apply();
  }

  static String chamadas(Context c) {
    StringBuilder s = new StringBuilder("Alô " + Versao.minha(c).versionName + ", Android " + Build.VERSION.RELEASE + ", " + Build.MODEL + "\n");
    s.append("Serviço do rádio: ").append(ServicoDoRadio.ha(c) ? "há" : "não há").append(", estado ").append(ServicoDoRadio.estado(c));
    s.append("\nPassar o som para o carro: ").append(Vigia.ligado(c) ? "ligado" : "desligado").append(ServicoDoRadio.central() != null ? ", o rádio deixa" : ", o rádio não deixa (" + ServicoDoRadio.porque + ")").append(", som agora ").append(ServicoDoRadio.som());
    s.append("\nA acompanhar: ").append(Vigia.vivo ? "sim" : "não");
    s.append("\nBluetooth do rádio, tipo ").append(ServicoDoRadio.inteiro("data.factory.bt_type")).append(", chamadas recentes: ").append(ServicoDoRadio.inteiro("state.bt.calllog_downloaded"));
    s.append("\nLista das recentes: ").append(recentes(c));
    String l = p(c).getString("linhas", "");
    return s.append("\n\nÚLTIMAS CHAMADAS\n").append(l.isEmpty() ? "nenhuma ainda" : l).toString().trim();
  }

  /** O rádio guarda as chamadas recentes do iPhone em content://carbt/calllog/ENDEREÇO. Aqui só se vê se deixa ler. */
  private static String recentes(Context c) {
    try {
      ProviderInfo f = c.getPackageManager().resolveContentProvider("carbt", 0);
      String quem = f == null ? "não encontrada" : f.packageName + (f.exported ? ", aberta" : ", fechada") + (f.readPermission == null ? "" : ", pede " + f.readPermission);
      String e = ServicoDoRadio.texto("state.bt.remote_addr").toUpperCase(Locale.ROOT);
      if (e.isEmpty()) return quem + "; sem endereço do iPhone";
      try (Cursor q = c.getContentResolver().query(Uri.parse("content://carbt/calllog").buildUpon().appendEncodedPath(e).build(), new String[] {"_id", "_type", "_begin"}, null, null, null)) {
        if (q == null) return quem + "; sem resposta";
        return quem + "; " + q.getCount() + " chamadas" + (q.moveToFirst() ? ", tipo " + q.getInt(1) + ", hora " + (q.getLong(2) > 0 ? "sim" : "não") : "");
      } catch (RuntimeException x) { return quem + "; " + x.getClass().getSimpleName() + ": " + x.getMessage(); }
    } catch (RuntimeException x) { return x.getClass().getSimpleName(); }
  }

  /** Em segundo plano; sem conta ou sem rede, fica para a próxima. */
  static void enviar(Context c, String mais) {
    final Context a = c.getApplicationContext();
    if (Conta.quem(a) == null) return;
    new Thread(() -> { try { Conta.enviarRelatorio(a, chamadas(a) + mais); } catch (Conta.Erro | RuntimeException e) { /* fica para a próxima */ } }).start();
  }
}
