import { useRef, useState } from "react";
import { API_BASE } from "@/lib/api";
import { Team, useData } from "@/lib/data";
import { Options, Result } from "./ui";

export function PhotoInput() {
  const [attached, set] = useState(false);
  const mine = useData<Team[]>(attached ? "/teams/mine" : null);
  return (
    <>
      <label>
        Public photo (optional)
        <input
          type="file"
          accept="image/jpeg,image/png,image/webp"
          onChange={(e) => set(!!e.currentTarget.files?.length)}
        />
      </label>
      {attached && (
        <>
          <label>
            Photo description
            <input name="photoDescription" required maxLength={160} />
          </label>
          <label>
            Team gallery
            <select name="galleryTeamId">
              <option value="">Feed only</option>
              <Options items={mine.data} />
            </select>
          </label>
          <small>
            Gallery posts require an official team representative. Share only
            photos you have permission to publish publicly.
          </small>
        </>
      )}
    </>
  );
}

export async function preparePhoto(file?: File) {
  if (!file) return undefined;
  if (
    file.size > 6 * 1024 * 1024 ||
    !["image/jpeg", "image/png", "image/webp"].includes(file.type)
  )
    throw Error("Choose a JPEG, PNG or WebP up to 6 MB.");
  let image: ImageBitmap | undefined;
  try {
    image = await createImageBitmap(file);
    const scale = Math.min(1, 1024 / Math.max(image.width, image.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round(image.width * scale));
    canvas.height = Math.max(1, Math.round(image.height * scale));
    const context = canvas.getContext("2d");
    if (!context) throw Error();
    context.drawImage(image, 0, 0, canvas.width, canvas.height);
    const data = canvas.toDataURL("image/jpeg", 0.78).split(",")[1];
    if (!data || data.length > 699052) throw Error();
    return data;
  } catch {
    throw Error("Could not process this photo. Try a smaller image.");
  } finally {
    image?.close();
  }
}

export function SportPhoto({
  id,
  description,
}: {
  id: string;
  description: string;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  const src = API_BASE + "/posts/" + id + "/photo";
  return (
    <>
      <button
        type="button"
        className="photo"
        aria-label={"Enlarge photo · " + description}
        onClick={() => dialog.current?.showModal()}
      >
        <img loading="lazy" decoding="async" src={src} alt={description} />
      </button>
      <dialog ref={dialog} className="photo-view" aria-label={description}>
        <div className="pad flow">
          <button
            type="button"
            className="btn secondary"
            onClick={() => dialog.current?.close()}
          >
            Close photo
          </button>
          <img src={src} alt={description} loading="lazy" />
          <p>{description}</p>
        </div>
      </dialog>
    </>
  );
}
export function Gallery({ team }: { team: string }) {
  const photos = useData<{ id: string; description: string }[]>(
    "/posts/gallery/" + team,
  );
  return (
    <details>
      <summary>Team gallery</summary>
      <Result load={photos} empty="No public team photos yet.">
        {(list) => (
          <div className="two">
            {list.map((photo) => (
              <SportPhoto key={photo.id} {...photo} />
            ))}
          </div>
        )}
      </Result>
    </details>
  );
}
