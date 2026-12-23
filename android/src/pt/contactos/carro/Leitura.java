package pt.contactos.carro;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Uma leitura completa: pede a agenda ao iPhone por Bluetooth e grava-a no rádio. Só corre uma de cada vez. */
@SuppressLint("MissingPermission")
final class Leitura {
  static final UUID AGENDA_DO_TELEMOVEL = UUID.fromString("0000112f-0000-1000-8000-00805f9b34fb");
  static final long INTERVALO = 10 * 60000;
  static final class Falha extends Exception {
    final String passo;
    Falha(String p, Exception e) { super("falhou ao " + p + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()), e); passo = p; }
  }
  private static final Object VEZ = new Object();
  private static volatile BluetoothSocket ligacao;
  private static volatile long ultimoSinal;

  static SharedPreferences notas(Context c) { return c.getSharedPreferences("leitura", Context.MODE_PRIVATE); }

  /** O iPhone que já foi lido uma vez pelo botão; null se ainda não houve nenhum. */
  static BluetoothDevice conhecido(Context c) {
    String m = notas(c).getString("aparelho", null);
    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
    return m == null || a == null || !a.isEnabled() ? null : a.getRemoteDevice(m);
  }

  static boolean recente(Context c) {
    long ha = System.currentTimeMillis() - notas(c).getLong("quando", 0);
    return ha >= 0 && ha < INTERVALO; // o relógio do rádio pode andar para trás
  }

  static int ler(Context c, BluetoothDevice d, Pbap.Progresso p) throws Falha {
    synchronized (VEZ) {
      String passo = "ligar";
      try {
        ultimoSinal = System.currentTimeMillis();
        final BluetoothSocket s = d.createRfcommSocketToServiceRecord(AGENDA_DO_TELEMOVEL);
        ligacao = s;
        // o Bluetooth não tem limite de tempo: sem sinal durante 30 s, fecha-se
        new Thread(() -> {
          while (ligacao == s) {
            if (System.currentTimeMillis() - ultimoSinal > 30000) { fechar(s); return; }
            try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
          }
        }).start();
        s.connect();
        passo = "pedir a agenda";
        ultimoSinal = System.currentTimeMillis();
        byte[] b = new Pbap(s.getInputStream(), s.getOutputStream()).agenda(total -> { ultimoSinal = System.currentTimeMillis(); p.bytes(total); });
        passo = "gravar no rádio";
        largar();
        int n = gravar(c, b);
        if (n > 0) notas(c).edit().putString("aparelho", d.getAddress()).putLong("quando", System.currentTimeMillis()).apply();
        return n;
      } catch (Exception e) { throw new Falha(passo, e); }
      finally { largar(); }
    }
  }

  static int gravar(Context c, byte[] vcard) throws Exception {
    List<Contacto> l = VCard.ler(vcard);
    if (!l.isEmpty()) guardar(c, l);
    return l.size();
  }

  /** Se nada mudou no iPhone, não mexe nos contactos. */
  static synchronized void guardar(Context c, List<Contacto> l) throws Exception {
    Agenda a = new Agenda(c.getContentResolver());
    StringBuilder tudo = new StringBuilder(), marca = new StringBuilder();
    for (Contacto x : l) tudo.append(x.nome).append('\t').append(x.numeros).append(x.tipos).append('\n');
    for (byte x : MessageDigest.getInstance("SHA-256").digest(tudo.toString().getBytes(StandardCharsets.UTF_8))) marca.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
    Map<String, Integer> m = a.porConta();
    Integer la = m == null ? null : m.get(Agenda.IMPORTADOS);
    if (la != null && la == l.size() && marca.toString().equals(notas(c).getString("marca", null))) return;
    a.substituir(l);
    notas(c).edit().putString("marca", marca.toString()).apply();
  }

  static void largar() { BluetoothSocket s = ligacao; ligacao = null; if (s != null) fechar(s); }
  private static void fechar(BluetoothSocket s) { try { s.close(); } catch (IOException e) { /* já fechado */ } }
}
