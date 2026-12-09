package com.example.charactermap.mail;

/** 보낼 메일 하나. 글자 메일만 보낸다. */
public record Mail(String to, String subject, String text) {}
