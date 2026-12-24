package pt.contactos.carro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;
import java.util.Locale;

/**
 * Acompanha as chamadas do iPhone, feitas ou recebidas, mesmo com o Alô fechado: diz quem liga e, quando o som abre no rádio, passa-o para o carro.
 * Se atenderem pelo carro ou pelo iPhone, o som não abre no rádio e não se mexe em nada: trocar aí trazia-o para o rádio.
 */
public class Vigia extends Service {
  private static final int PASSO = 200;
  /** Quando o Alô pediu uma chamada. Nessas o som abre sempre no rádio, mesmo que ele não o diga. */
  private static volatile long pedida = -1;
  static volatile boolean vivo;
  static void pediu() { pedida = SystemClock.elapsedRealtime(); }

  static void comecar(Context c) {
    if (!ServicoDoRadio.ha(c)) return;
    try { Intent i = new Intent(c, Vigia.class); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); }
    catch (RuntimeException e) { Leitura.notas(c).edit().putString("som", "o Android não deixou vigiar: " + e.getClass().getSimpleName()).apply(); }
  }
  static boolean ligado(Context c) { return Leitura.notas(c).getBoolean("som_no_carro", true); }

  private final Handler h = new Handler(Looper.getMainLooper());
  private final StringBuilder diario = new StringBuilder();
  private BroadcastReceiver r;
  private int estado, som, vezes, avisos, largou;
  private long inicio, pode, proxima, aviso;
  private boolean nossa, recebida, abriu, feito;
  private volatile String quem;

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public void onCreate() {
    super.onCreate();
    Notification.Builder n;
    if (Build.VERSION.SDK_INT >= 26) {
      getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("chamadas", "Chamadas", NotificationManager.IMPORTANCE_MIN));
      n = new Notification.Builder(this, "chamadas");
    } else n = new Notification.Builder(this).setPriority(Notification.PRIORITY_MIN);
    n.setSmallIcon(R.drawable.telefone).setContentTitle("Alô").setContentText("A acompanhar as chamadas do iPhone").setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Principal.class), PendingIntent.FLAG_IMMUTABLE));
    if (Build.VERSION.SDK_INT >= 34) startForeground(1, n.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(1, n.build());
    r = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { mudou(i.getIntExtra("current_state", 0)); } };
    ServicoDoRadio.ouvir(this, r);
    vivo = true;
    h.postDelayed(enviar, 5000);
  }
  private final Runnable enviar = () -> Relatorio.enviar(this, "");
  @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
  @Override public void onDestroy() { vivo = false; h.removeCallbacksAndMessages(null); unregisterReceiver(r); super.onDestroy(); }

  private void mudou(int e) {
    if (e == estado) return;
    long agora = SystemClock.elapsedRealtime();
    boolean havia = estado >= ServicoDoRadio.A_CHAMAR;
    estado = e;
    if (e < ServicoDoRadio.A_CHAMAR) { if (havia) { nota("fim"); h.removeCallbacks(ver); Relatorio.nota(this, diario.toString()); h.removeCallbacks(enviar); h.postDelayed(enviar, 3000); }
      else Relatorio.nota(this, "estado " + e); return; }
    if (!havia) {
      inicio = agora; pode = -1; proxima = 0; vezes = avisos = largou = 0; abriu = feito = false; quem = null; recebida = e == ServicoDoRadio.A_RECEBER;
      nossa = !recebida && pedida >= 0 && agora - pedida < 15000; pedida = -1;
      som = ServicoDoRadio.som();
      diario.setLength(0); diario.append(recebida ? "recebida" : nossa ? "feita no Alô" : "feita fora do Alô").append(", som ").append(som);
      if (recebida) procurarNome();
    } else nota("estado " + e);
    // a tocar ainda não se mexe: não se sabe onde vão atender
    if (pode < 0 && e != ServicoDoRadio.A_RECEBER) pode = agora;
    h.removeCallbacks(ver); h.post(ver);
  }

  private final Runnable ver = new Runnable() { @Override public void run() {
    long agora = SystemClock.elapsedRealtime();
    int s = ServicoDoRadio.som();
    if (s != som) { som = s; abriu = true; nota("som " + s); if (vezes > 0 && s == ServicoDoRadio.FORA_DO_RADIO) feito = true; }
    if (estado == ServicoDoRadio.A_RECEBER && quem != null && avisos < 4 && agora >= aviso) {
      avisos++; aviso = agora + 3500; Toast.makeText(Vigia.this, "📞 " + quem, Toast.LENGTH_LONG).show();
    }
    if (pode >= 0 && !feito && ligado(Vigia.this) && agora >= proxima) {
      long ha = agora - pode;
      // 0 desde o início pode ter sobrado da chamada anterior: dá tempo ao som para abrir
      if (s == ServicoDoRadio.NO_RADIO && (abriu || ha >= 1000)) trocar(agora);
      else if (nossa && !abriu && ha >= 2000) { trocar(agora); feito = true; }
      // o rádio pode não avisar que o som abriu nele: pede-lhe que o largue, o que não faz mal se já estiver no carro
      else if (!nossa && !abriu && largou < 2 && ha >= (largou == 0 ? 1000 : 3000)) { largou++; nota(ServicoDoRadio.largarSom() ? "pedi para largar o som" : "o rádio não deixou"); }
    }
    if (pode < 0 || !feito && agora - pode < 60000) h.postDelayed(this, PASSO);
  } };

  private void trocar(long agora) {
    vezes++; proxima = agora + 1500;
    if (ServicoDoRadio.trocarSom()) nota("troquei"); else { nota("o rádio não deixou"); feito = true; if (nossa) Toast.makeText(this, "Não consegui passar o som para o carro. Toca nas duas setas.", Toast.LENGTH_LONG).show(); }
    if (vezes == 3) feito = true;
  }

  private void nota(String t) {
    diario.append(String.format(Locale.ROOT, "; %.1f s ", (SystemClock.elapsedRealtime() - inicio) / 1000f)).append(t);
    Leitura.notas(this).edit().putString("som", diario.toString()).apply();
  }

  /** O número pode chegar um pouco depois do toque. */
  private void procurarNome() {
    final long esta = inicio;
    new Thread(() -> {
      try {
        String n = "";
        for (int i = 0; i < 15 && n.isEmpty(); i++) { if (i > 0) Thread.sleep(200); n = ServicoDoRadio.numero(); }
        if (n.replaceAll("\\D", "").length() < 3) return;
        String k = Juntar.num(n);
        for (String[] c : new Agenda(getContentResolver()).lista()) if (Juntar.num(c[1]).equals(k)) { if (inicio == esta) quem = c[0]; return; }
      } catch (InterruptedException | RuntimeException e) { /* sem nome: o ecrã do rádio mostra o número */ }
    }).start();
  }
}
