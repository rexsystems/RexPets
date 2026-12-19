const root = "rexpets";

export const rexpets = {
  label: "RexPets",
  items: [
    { label: "Overview", slug: root },
    {
      label: "Getting started",
      items: [
        { label: "Installation", slug: `${root}/getting-started/installation` },
        { label: "Requirements", slug: `${root}/getting-started/requirements` },
      ],
    },
    {
      label: "Configuration",
      items: [
        { label: "Settings", slug: `${root}/configuration/overview` },
        { label: "Pets", slug: `${root}/configuration/pets` },
      ],
    },
    {
      label: "Guides",
      items: [
        { label: "Levels and perks", slug: `${root}/guides/levels-and-perks` },
        { label: "Eggs, candy and the shop", slug: `${root}/guides/items` },
      ],
    },
    {
      label: "Reference",
      items: [
        { label: "Commands", slug: `${root}/reference/commands` },
        { label: "Permissions", slug: `${root}/reference/permissions` },
        { label: "Placeholders", slug: `${root}/reference/placeholders` },
      ],
    },
  ],
};
