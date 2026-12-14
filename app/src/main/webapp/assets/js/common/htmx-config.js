// このファイルはHTMX本体を読み込んだ後に実行する

htmx.config.allowEval = false;
htmx.config.allowScriptTags = false;
htmx.config.includeIndicatorStyles = false;
// 日付入力などの差し替え時に、古い要素のインラインスタイルをコピーしない。
htmx.config.attributesToSettle = ["class", "width", "height"];
htmx.config.historyRestoreAsHxRequest = false;
htmx.config.timeout = 15000;
