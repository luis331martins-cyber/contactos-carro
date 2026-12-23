package pt.contactos.carro;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.bluetooth.BluetoothDevice;

/** Atualiza os contactos sem abrir a app. Se falhar, tenta outra vez na próxima ligação do iPhone. */
public class Atualizador extends JobService {
  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(() -> {
      String r;
      try {
        BluetoothDevice d = Leitura.conhecido(this);
        if (d == null || Leitura.recente(this)) { jobFinished(p, false); return; }
        r = "leu " + Leitura.ler(this, d, x -> { }) + " contactos";
      } catch (Leitura.Falha | RuntimeException e) { r = String.valueOf(e.getMessage()); }
      Leitura.notas(this).edit().putString("resumo", r + " (sozinha)").apply();
      jobFinished(p, false);
    }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { Leitura.largar(); return false; }
}
