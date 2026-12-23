package pt.contactos.carro;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Com sessão iniciada, vai à conta de hora a hora, sempre que houver internet, mesmo com a app fechada. */
public class PelaConta extends JobService {
  static void marcar(Context c) {
    ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(new JobInfo.Builder(2, new ComponentName(c, PelaConta.class))
        .setPeriodic(3600000).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
  }
  static void desmarcar(Context c) { ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancel(2); }

  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(() -> {
      String r;
      try { r = "conta: " + Conta.atualizar(this) + " contactos (sozinha)"; }
      catch (Conta.Erro | RuntimeException e) { r = "conta: " + e.getMessage() + " (sozinha)"; }
      Leitura.notas(this).edit().putString("resumo", r).apply();
      jobFinished(p, false);
    }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return false; }
}
