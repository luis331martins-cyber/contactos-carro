package pt.contactos.carro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** O rádio ligou-se, ou o Alô foi atualizado: volta a acompanhar as chamadas. */
public class AoArrancar extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) Vigia.comecar(c);
  }
}
