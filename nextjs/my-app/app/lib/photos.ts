const MAX_SIDE = 1600;

// Makes a photo smaller before sending it, so uploads are quick on mobile data.
// It also turns phone photos the right way up. The backend still checks every file itself.
export async function shrinkPhoto(file: File): Promise<File> {
  let picture: ImageBitmap;
  try {
    picture = await createImageBitmap(file, { imageOrientation: "from-image" });
  } catch {
    throw new Error(`${file.name} is not a picture we can open. Use a JPEG or PNG photo.`);
  }
  const scale = Math.min(1, MAX_SIDE / Math.max(picture.width, picture.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.max(1, Math.round(picture.width * scale));
  canvas.height = Math.max(1, Math.round(picture.height * scale));
  const pen = canvas.getContext("2d")!;
  pen.fillStyle = "white"; // JPEG has no see-through parts
  pen.fillRect(0, 0, canvas.width, canvas.height);
  pen.drawImage(picture, 0, 0, canvas.width, canvas.height);
  picture.close();
  const blob = await new Promise<Blob | null>((done) => canvas.toBlob(done, "image/jpeg", 0.85));
  if (!blob) throw new Error(`${file.name} could not be prepared. Try another photo.`);
  return new File([blob], "photo.jpg", { type: "image/jpeg" });
}
