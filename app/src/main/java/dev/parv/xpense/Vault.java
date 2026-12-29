package dev.parv.xpense;

import java.io.*;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import static dev.parv.xpense.Book.*;

/** Versioned, bounded binary data. Never deserialize Java objects from a document. */
final class Vault {
    static final int MAX=32*1024*1024;
    private static final int HEADER=0x58504e01;
    private static LocalDate date(DataInputStream in)throws IOException{return LocalDate.ofEpochDay(in.readLong());}
    private static void payments(DataOutputStream out,List<Payment> list)throws IOException{
        out.writeInt(list.size());
        for(Payment p:list){out.writeLong(p.date().toEpochDay());out.writeLong(p.amount());}
    }
    private static List<Payment> payments(DataInputStream in)throws IOException{
        List<Payment> result=new ArrayList<>();
        int size=in.readInt(); valid(size>=0 && size<=100000);
        while(size-->0)result.add(new Payment(date(in),in.readLong()));
        return Collections.unmodifiableList(result);
    }
    static byte[] encode(Row r)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(b);
        if(r instanceof Category v) {
            out.writeByte(1);
            out.writeUTF(v.id());
            out.writeUTF(v.name());
            out.writeInt(v.icon());
            out.writeBoolean(v.treat());
            out.writeBoolean(v.hidden());
        }
        else if(r instanceof Expense v) {
            out.writeByte(2);
            out.writeUTF(v.id());
            out.writeLong(v.date().toEpochDay());
            out.writeLong(v.amount());
            out.writeUTF(v.category());
            out.writeUTF(v.note());
            out.writeBoolean(v.planned());
            out.writeBoolean(v.treat());
            out.writeUTF(v.answer());
            out.writeLong(v.timestamp());
            out.writeUTF(v.hash());
            out.writeUTF(v.ref());
            out.writeUTF(v.iso());
            out.writeLong(v.original());
            out.writeUTF(v.price());
            out.writeUTF(v.quoted());
        }
        else if(r instanceof Limit v) {
            out.writeByte(3);
            out.writeUTF(v.id());
            out.writeUTF(v.month().toString());
            out.writeUTF(v.category());
            out.writeLong(v.amount());
        }
        else if(r instanceof Zero v) {
            out.writeByte(4);
            out.writeUTF(v.id());
            out.writeLong(v.date().toEpochDay());
        }
        else if(r instanceof Pending v) {
            out.writeByte(5);
            out.writeUTF(v.id());
            out.writeLong(v.date().toEpochDay());
            out.writeLong(v.amount());
            out.writeUTF(v.source());
            out.writeLong(v.timestamp());
            out.writeUTF(v.hash());
            out.writeUTF(v.ref());
            out.writeUTF(v.reason());
        }
        else if(r instanceof Receipt v) {
            out.writeByte(6);
            out.writeUTF(v.id());
            out.writeLong(v.timestamp());
            out.writeUTF(v.ref());
            out.writeLong(v.amount());
        }
        else if(r instanceof Bill v) {
            out.writeByte(7);
            out.writeUTF(v.id());
            out.writeUTF(v.name());
            out.writeLong(v.amount());
            out.writeLong(v.due().toEpochDay());
            out.writeInt(v.anchor());
            out.writeInt(v.lead());
            out.writeBoolean(v.trial());
            out.writeBoolean(v.done());
        }
        else if(r instanceof Loan v) {
            out.writeByte(8);
            out.writeUTF(v.id());
            out.writeUTF(v.name());
            out.writeLong(v.amount());
            out.writeLong(v.date().toEpochDay());
            out.writeBoolean(v.lent());
            out.writeUTF(v.apr());
            out.writeBoolean(v.compound());
            payments(out,v.paid());
        }
        else if(r instanceof Quote v) {
            out.writeByte(9);
            out.writeUTF(v.id());
            out.writeUTF(v.iso());
            out.writeUTF(v.price());
            out.writeLong(v.date().toEpochDay());
        }
        else if(r instanceof Start v) {
            out.writeByte(10);
            out.writeUTF(v.id());
            out.writeLong(v.date().toEpochDay());
        }
        else throw new IOException("Unknown row type");
        return b.toByteArray();
    }
    static Row decode(byte[] bytes)throws IOException{
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
        Row row=switch(in.readUnsignedByte()){
            case 1 -> new Category(in.readUTF(), in.readUTF(), in.readInt(), in.readBoolean(), in.readBoolean());
            case 2 -> new Expense(in.readUTF(), date(in), in.readLong(), in.readUTF(), in.readUTF(), in.readBoolean(), in.readBoolean(), in.readUTF(), in.readLong(), in.readUTF(), in.readUTF(), in.readUTF(), in.readLong(), in.readUTF(), in.readUTF());
            case 3 -> new Limit(in.readUTF(), YearMonth.parse(in.readUTF()), in.readUTF(), in.readLong());
            case 4 -> new Zero(in.readUTF(), date(in));
            case 5 -> new Pending(in.readUTF(), date(in), in.readLong(), in.readUTF(), in.readLong(), in.readUTF(), in.readUTF(), in.readUTF());
            case 6 -> new Receipt(in.readUTF(), in.readLong(), in.readUTF(), in.readLong());
            case 7 -> new Bill(in.readUTF(), in.readUTF(), in.readLong(), date(in), in.readInt(), in.readInt(), in.readBoolean(), in.readBoolean());
            case 8 -> new Loan(in.readUTF(), in.readUTF(), in.readLong(), date(in), in.readBoolean(), in.readUTF(), in.readBoolean(), payments(in));
            case 9 -> new Quote(in.readUTF(), in.readUTF(), in.readUTF(), date(in));
            case 10 -> new Start(in.readUTF(), date(in));
            default -> throw new IOException("Newer format");
        };
        valid(in.available()==0);
        return row;
    }
    static byte[] read(InputStream stream,int max)throws IOException{
        try(InputStream in=stream; ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){
                if(n+out.size()>max)throw new IOException("Size limit");
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    private static Cipher cipher(int mode,char[] password,byte[] salt,byte[] iv)throws GeneralSecurityException{
        PBEKeySpec p=new PBEKeySpec(password,salt,600000,256);
        byte[] key=null;
        try{
            key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(p).getEncoded();
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            c.updateAAD(new byte[]{'X','P','N',1});
            return c;
        }finally{p.clearPassword();if(key!=null)Arrays.fill(key,(byte)0);}
    }
    static byte[] seal(Book book,char[] password)throws Exception{
        book.validate();
        SecureRandom random=new SecureRandom();
        byte[] salt=new byte[16],iv=new byte[12];random.nextBytes(salt);random.nextBytes(iv);
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        DataOutputStream data=new DataOutputStream(body);
        data.writeInt(book.rows.size());
        for(Row row:book.rows.values()){
            byte[] encoded=encode(row);
            data.writeInt(encoded.length);data.write(encoded);
            if(body.size()>MAX-48)throw new IOException("Backup exceeds 32 MiB");
        }
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(HEADER);out.write(salt);out.write(iv);
        out.write(cipher(Cipher.ENCRYPT_MODE,password,salt,iv).doFinal(body.toByteArray()));
        return bytes.toByteArray();
    }
    static Book open(byte[] file,char[] password)throws Exception{
        valid(file.length>=52 && file.length<=MAX);
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(file));
        valid(in.readInt()==HEADER);
        byte[] salt=new byte[16],iv=new byte[12];in.readFully(salt);in.readFully(iv);
        byte[] plain=cipher(Cipher.DECRYPT_MODE,password,salt,iv).doFinal(file,32,file.length-32);
        try {
            DataInputStream data=new DataInputStream(new ByteArrayInputStream(plain));
            int count=data.readInt();valid(count>0 && count<=300000);
            Book result=new Book();
            for(int i=0;i<count;i++){
                int n=data.readInt();valid(n>0 && n<=data.available());
                byte[] bytes=new byte[n];data.readFully(bytes);
                Row row=decode(bytes);valid(!result.rows.containsKey(row.id()));result.put(row);
            }
            valid(data.available()==0);result.validate();
            return result;
        }finally{Arrays.fill(plain,(byte)0);}
    }
}
