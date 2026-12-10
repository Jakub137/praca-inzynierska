import { useEffect, useRef, useState } from "react";

type FocusRequest<Field extends string> = { readonly field: Field };

export function useFieldFocus<Field extends string>() {
  const [request, setRequest] = useState<FocusRequest<Field>>();
  const fieldRefs = useRef(new Map<Field, HTMLInputElement | null>());

  // Focus moves after the render that shows the error, so aria-describedby is already in place.
  useEffect(() => {
    if (request) {
      fieldRefs.current.get(request.field)?.focus();
    }
  }, [request]);

  function registerRef(field: Field) {
    return (element: HTMLInputElement | null) => {
      fieldRefs.current.set(field, element);
    };
  }

  function focusField(field: Field) {
    setRequest({ field });
  }

  return { registerRef, focusField };
}
