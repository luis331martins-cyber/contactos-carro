package pt.contactos.carro;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** O lado do carro no PBAP: pede a agenda ao telemóvel por OBEX, em cima de uma ligação já aberta. */
final class Pbap {
  interface Progresso { void bytes(int total); }
  static final class Recusado extends IOException {
    final int codigo;
    Recusado(int c) { super("OBEX 0x" + Integer.toHexString(c)); codigo = c; }
  }
  private static final int MAXIMO = 64 << 20;
  // 796135f0-f0c5-11d8-0966-0800200c9a66
  private static final byte[] ALVO = {0x79, 0x61, 0x35, (byte) 0xf0, (byte) 0xf0, (byte) 0xc5, 0x11, (byte) 0xd8, 0x09, 0x66, 0x08, 0x00, 0x20, 0x0c, (byte) 0x9a, 0x66};
  private final DataInputStream in;
  private final OutputStream out;
  private byte[] ligacao = {};

  Pbap(InputStream in, OutputStream out) { this.in = new DataInputStream(in); this.out = out; }

  byte[] agenda(Progresso p) throws IOException {
    ligar();
    // formato 3.0, até 65535 contactos, a começar no 0, só VERSION, FN, N e TEL
    byte[] params = {0x06, 8, 0, 0, 0, 0, 0, 0, 0, (byte) 0x87, 0x07, 1, 1, 0x04, 2, (byte) 0xff, (byte) 0xff, 0x05, 2, 0, 0};
    byte[] pedido = juntar(ligacao, cabecalho(0x01, "telecom/pb.vcf\0".getBytes(StandardCharsets.UTF_16BE)),
        cabecalho(0x42, "x-bt/phonebook\0".getBytes(StandardCharsets.US_ASCII)), cabecalho(0x4c, params));
    ByteArrayOutputStream tudo = new ByteArrayOutputStream();
    while (true) {
      enviar(0x83, pedido);
      int codigo = in.readUnsignedByte();
      byte[] corpo = resto();
      if (codigo != 0x90 && codigo != 0xa0) throw new Recusado(codigo);
      cabecalhos(corpo, 0, tudo);
      if (tudo.size() > MAXIMO) throw new IOException("Agenda demasiado grande");
      p.bytes(tudo.size());
      if (codigo == 0xa0) break;
      pedido = ligacao;
    }
    try { enviar(0x81, ligacao); } catch (IOException e) { /* já temos tudo */ }
    return tudo.toByteArray();
  }

  private void ligar() throws IOException {
    // versão 1.0, sem opções, pacotes até 0x2000
    enviar(0x80, juntar(new byte[] {0x10, 0, 0x20, 0}, cabecalho(0x46, ALVO)));
    int codigo = in.readUnsignedByte();
    byte[] corpo = resto();
    if (codigo != 0xa0) throw new Recusado(codigo);
    cabecalhos(corpo, 4, null);
  }

  private byte[] resto() throws IOException {
    int n = in.readUnsignedShort();
    if (n < 3) throw new IOException("Resposta inválida");
    byte[] b = new byte[n - 3];
    in.readFully(b);
    return b;
  }

  private void cabecalhos(byte[] b, int i, ByteArrayOutputStream corpo) throws IOException {
    while (i < b.length) {
      int id = b[i] & 0xff, tipo = id >> 6, tam;
      if (tipo == 2) tam = 2;
      else if (tipo == 3) tam = 5;
      else { if (i + 3 > b.length) throw new IOException("Resposta inválida"); tam = (b[i + 1] & 0xff) << 8 | b[i + 2] & 0xff; if (tam < 3) throw new IOException("Resposta inválida"); }
      if (i + tam > b.length) throw new IOException("Resposta inválida");
      if (id == 0xcb) { ligacao = new byte[5]; System.arraycopy(b, i, ligacao, 0, 5); }
      if ((id == 0x48 || id == 0x49) && corpo != null) corpo.write(b, i + 3, tam - 3);
      i += tam;
    }
  }

  private void enviar(int op, byte[] corpo) throws IOException {
    int n = corpo.length + 3;
    out.write(juntar(new byte[] {(byte) op, (byte) (n >> 8), (byte) n}, corpo));
    out.flush();
  }

  private static byte[] cabecalho(int id, byte[] v) {
    int n = v.length + 3;
    return juntar(new byte[] {(byte) id, (byte) (n >> 8), (byte) n}, v);
  }

  private static byte[] juntar(byte[]... partes) {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    for (byte[] p : partes) b.write(p, 0, p.length);
    return b.toByteArray();
  }
}
