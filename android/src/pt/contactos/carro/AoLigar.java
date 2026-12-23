package pt.contactos.carro;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** O iPhone ligou-se ao rádio: marca uma atualização para daí a 20 s, para não estorvar a ligação do telefone. */
public class AoLigar extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    if (!BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction())) return;
    BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
    if (Conta.quem(c) != null) return; // com conta, o Bluetooth fica só para as chamadas
    if (d == null || !d.getAddress().equals(Leitura.notas(c).getString("aparelho", null)) || Leitura.recente(c)) return;
    ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(
        new JobInfo.Builder(1, new ComponentName(c, Atualizador.class)).setMinimumLatency(20000).setOverrideDeadline(60000).build());
  }
}
