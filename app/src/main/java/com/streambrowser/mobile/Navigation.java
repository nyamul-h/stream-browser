package com.streambrowser.mobile;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
final class Navigation {
 static boolean looksLikeAddress(String value){return !value.matches(".*\\s.*")&&(value.equals("localhost")||value.matches("(?i)(localhost|[a-z0-9-]+(?:\\.[a-z0-9-]+)+)(?::[0-9]+)?(?:[/?#].*)?"));}
 static String searchUrl(int engine,String query){String base=engine==1?"https://duckduckgo.com/?q=":engine==2?"https://www.youtube.com/results?search_query=":"https://www.google.com/search?q=";try{return base+URLEncoder.encode(query,StandardCharsets.UTF_8.name());}catch(java.io.UnsupportedEncodingException impossible){throw new AssertionError(impossible);}}
}
