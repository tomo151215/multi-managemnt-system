import { copyFile, mkdir } from "node:fs/promises";

var destination = new URL(
    "../src/main/webapp/assets/vendor/",
    import.meta.url
);

// コピー先のフォルダーを作る
await mkdir(destination, { recursive: true });

const callyDestination = new URL("cally/", destination);
await mkdir(callyDestination, { recursive: true });
await copyFile(new URL("../node_modules/cally/dist/cally.js", import.meta.url),
    new URL("cally.js", callyDestination));
await copyFile(new URL("../node_modules/cally/LICENSE", import.meta.url),
    new URL("LICENSE", callyDestination));

// 集計グラフと画面遷移。外部CDNには接続しない。
await copyFile(new URL("../node_modules/chart.js/dist/chart.umd.min.js", import.meta.url),
    new URL("chart.umd.min.js", destination));
await copyFile(new URL("../node_modules/chart.js/LICENSE.md", import.meta.url),
    new URL("chart.LICENSE", destination));
await copyFile(new URL("../node_modules/gsap/dist/gsap.min.js", import.meta.url),
    new URL("gsap.min.js", destination));

// HTMX本体をコピーする
await copyFile(
    new URL("../node_modules/htmx.org/dist/htmx.min.js", import.meta.url),
    new URL("htmx.min.js", destination)
);

// ライセンスもコピーする
await copyFile(
    new URL("../node_modules/htmx.org/LICENSE", import.meta.url),
    new URL("htmx.LICENSE", destination)
);

// ブランドと日時用のラテン文字だけをローカル配信する。
const font = new URL("../node_modules/@fontsource-variable/space-grotesk/", import.meta.url);
await copyFile(new URL("files/space-grotesk-latin-wght-normal.woff2", font),
    new URL("space-grotesk.woff2", destination));
await copyFile(new URL("LICENSE", font), new URL("space-grotesk.LICENSE", destination));

const logoFont = new URL("../node_modules/@fontsource/black-ops-one/", import.meta.url);
await copyFile(new URL("files/black-ops-one-latin-400-normal.woff2", logoFont),
    new URL("black-ops-one.woff2", destination));
await copyFile(new URL("LICENSE", logoFont), new URL("black-ops-one.LICENSE", destination));
