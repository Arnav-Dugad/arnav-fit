-- Firebase replaced registration tokens with installation ids.
ALTER TABLE device RENAME COLUMN token TO id;
