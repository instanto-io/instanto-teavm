"use strict";
let b = 7;
let c = function(value) { return this === undefined ? value + 7 : -1000; };
let d = { value: 7 };
let var$1 = 7;
globalThis.readLexicalB = () => b;
