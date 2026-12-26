-- Unicité des noms de spécialité sans distinction de casse.
create unique index specialties_name_ci on specialties(lower(name));
