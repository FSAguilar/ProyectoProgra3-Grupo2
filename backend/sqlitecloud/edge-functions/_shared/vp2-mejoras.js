function vp2Id(value) {
    return typeof value === "string" && value.length > 0 && value.length <= 128 && value === value.trim();
}

function vp2Text(value, max) {
    if (typeof value !== "string") return null;
    const text = value.trim();
    return text && !text.includes("\u0000") && !/[\uD800-\uDFFF]/u.test(text) && [...text].length <= max ? text : null;
}
