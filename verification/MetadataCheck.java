import org.libtorrent4j.*;
import java.nio.file.*;
public class MetadataCheck {
 public static void main(String[] args)throws Exception {
  TorrentInfo info=new TorrentInfo(Files.readAllBytes(Path.of(args[0])));
  if(!info.isValid()||info.numFiles()!=1||info.numPieces()!=25||info.pieceLength()!=16384)throw new AssertionError("Torrent metadata mismatch");
  if(!info.files().filePath(0).equals("test.mp4")||info.files().fileSize(0)!=400000||info.files().fileOffset(0)!=0)throw new AssertionError("File metadata mismatch");
  if(!info.infoHash().toString().equals("8fe77ce75e61ea6cb611c1977389460f46b4f25c"))throw new AssertionError("Hash mismatch");
  System.out.println("PASS: native library load, torrent parse, content hash, file offset/size and piece count");
 }
}
