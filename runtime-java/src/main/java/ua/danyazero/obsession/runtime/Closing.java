package ua.danyazero.obsession.runtime;

record Closing(byte[] text, boolean boundary, Closing below) { }
