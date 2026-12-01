import Image from "next/image";

type ClubLogoProps = {
  /** Compact for sidebar / mobile header */
  size?: "sm" | "md" | "lg";
  showWordmark?: boolean;
  className?: string;
};

const SIZES = {
  sm: "h-8",
  md: "h-11",
  lg: "h-16",
} as const;

export function ClubLogo({
  size = "md",
  showWordmark = false,
  className = "",
}: ClubLogoProps) {
  return (
    <div className={`flex items-center gap-3 ${className}`}>
      <Image
        src="/ensem-logo.png"
        alt="ENSEM Engineering Junior-Entreprise"
        width={413}
        height={181}
        className={`${SIZES[size]} w-auto object-contain`}
        style={{ width: "auto" }}
        priority
      />
      {showWordmark ? (
        <div className="min-w-0">
          <p className="truncate font-[family-name:var(--font-syne)] text-[0.95rem] font-bold tracking-tight text-ink">
            ENSEM Platform
          </p>
          <p className="truncate text-[0.7rem] text-muted">Junior-Entreprise</p>
        </div>
      ) : null}
    </div>
  );
}
