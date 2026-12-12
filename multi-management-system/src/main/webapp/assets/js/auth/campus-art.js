// 外周から連続する紙白だけを表示用マスクにする。校舎内部の白は残す。
async function maskPaper(image) {
    await image.decode();
    const { naturalWidth: width, naturalHeight: height } = image;
    const canvas = document.createElement("canvas");
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext("2d");
    context.drawImage(image, 0, 0);
    const pixels = context.getImageData(0, 0, width, height);
    const { data } = pixels;
    const queue = new Uint32Array(width * height);
    const visited = new Uint8Array(queue.length);
    let count = 0;

    // 紙の細かい凹凸は近傍の平均で判定し、元のRGBは変更しない。
    const sample = document.createElement("canvas");
    sample.width = Math.ceil(width / 5);
    sample.height = Math.ceil(height / 5);
    const small = sample.getContext("2d");
    small.imageSmoothingQuality = "high";
    small.drawImage(image, 0, 0, sample.width, sample.height);
    context.drawImage(sample, 0, 0, width, height);
    const tones = context.getImageData(0, 0, width, height).data;

    function visit(index) {
        if (visited[index]) return;

        const offset = index * 4;
        const white = Math.min(tones[offset], tones[offset + 1], tones[offset + 2]);
        if (white < 218) return;
        visited[index] = 1;
        data[offset + 3] = (239 - white) * 255 / 21;
        queue[count++] = index;
    }

    for (let x = 0; x < width; x++) {
        visit(x);
        visit(width * (height - 1) + x);
    }
    for (let y = 0; y < height; y++) {
        visit(y * width);
        visit((y + 1) * width - 1);
    }
    for (let i = 0; i < count; i++) {
        const index = queue[i];
        if (index % width) visit(index - 1);
        if (index % width < width - 1) visit(index + 1);
        if (index >= width) visit(index - width);
        if (index < queue.length - width) visit(index + width);
    }

    // 外壁の白が紙白と連続するため、校舎の内側は元の不透明度を保つ。
    // 座標は昼景の原寸（1152 × 864）に対応する。
    small.clearRect(0, 0, sample.width, sample.height);
    small.scale(sample.width / 1152, sample.height / 864);
    small.filter = "blur(2px)";
    small.fill(new Path2D("M180 433 L304 360 L423 437 L448 297 L633 245 " +
        "Q708 135 832 178 L865 208 L968 199 L947 531 L840 594 " +
        "L668 666 L435 665 L236 617 Z"));
    context.clearRect(0, 0, width, height);
    context.drawImage(sample, 0, 0, width, height);
    const building = context.getImageData(0, 0, width, height).data;
    for (let i = 3; i < data.length; i += 4) {
        data[i] = Math.max(data[i], building[i]);
    }
    context.putImageData(pixels, 0, 0);
    canvas.setAttribute("role", "img");
    canvas.setAttribute("aria-label", image.alt);
    image.replaceWith(canvas);
}

document.querySelectorAll(".login-poster img").forEach(image => {
    maskPaper(image).catch(() => {
        // Canvas が利用できない場合は元画像を表示する。
    });
});
