package com.streambrowser.mobile;
public final class NavigationCheck {
 public static void main(String[] args){
  check(Navigation.searchUrl(0,"cats & dogs").equals("https://www.google.com/search?q=cats+%26+dogs"));
  check(Navigation.searchUrl(1,"বাংলা").startsWith("https://duckduckgo.com/?q=%"));
  check(Navigation.searchUrl(2,"music #1").equals("https://www.youtube.com/results?search_query=music+%231"));
  check(Navigation.searchUrl(99,"test").startsWith("https://www.google.com/"));
  check(Navigation.looksLikeAddress("example.com/path?q=a"));
  check(Navigation.looksLikeAddress("192.168.1.2:8080/movie.mp4"));
  check(!Navigation.looksLikeAddress("movie.mp4 trailer"));
  check(!Navigation.looksLikeAddress("javascript:alert(1)"));
  System.out.println("PASS: engine routing, encoding and address/search classification");
 }
 static void check(boolean ok){if(!ok)throw new AssertionError();}
}
